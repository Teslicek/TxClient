package com.teslicek.txoptimizations;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfo;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkSamplerCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkViewport;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

public final class ScreenCopyDraw {

    private static final String VERTEX = """
            #version 450
            void main() {
                vec2 corner = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
                gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String FRAGMENT = """
            #version 450
            layout(set = 0, binding = 0) uniform sampler2D Source;
            layout(push_constant) uniform Flip {
                int lastRow;
            } flip;
            layout(location = 0) out vec4 color;
            void main() {
                ivec2 pixel = ivec2(gl_FragCoord.xy);
                color = texelFetch(Source, ivec2(pixel.x, flip.lastRow - pixel.y), 0);
            }
            """;

    private static final int PUSH_DESCRIPTOR_LAYOUT  = 1;
    private static final int LAYOUT_GENERAL          = 1;
    private static final int LAYOUT_COLOR_ATTACHMENT = 2;
    private static final int ALL_COLOR_COMPONENTS    = 15;

    private final VulkanDevice device;
    private final long         sampler;
    private final long         setLayout;
    private final long         pipelineLayout;
    private final long         pipeline;

    public ScreenCopyDraw(VulkanDevice device, int format) {
        if (!supports(format))
            throw new IllegalArgumentException("The screen copy draw only writes RGBA8 or BGRA8 swapchains, not format " + format);

        this.device = device;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDevice   vkDevice = device.vkDevice();
            LongBuffer handle   = stack.mallocLong(1);

            VulkanUtils.crashIfFailure(device, VK10.vkCreateSampler(vkDevice, VkSamplerCreateInfo.calloc(stack).sType$Default().magFilter(VK10.VK_FILTER_NEAREST).minFilter(VK10.VK_FILTER_NEAREST).mipmapMode(VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST).addressModeU(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE), null, handle), "Failed to create the screen copy sampler");
            this.sampler = handle.get(0);

            VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(1, stack).binding(0).descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);

            VulkanUtils.crashIfFailure(device, VK10.vkCreateDescriptorSetLayout(vkDevice, VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().flags(PUSH_DESCRIPTOR_LAYOUT).pBindings(binding), null, handle), "Failed to create the screen copy descriptor layout");
            this.setLayout = handle.get(0);

            VkPushConstantRange.Buffer push = VkPushConstantRange.calloc(1, stack).stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT).offset(0).size(Integer.BYTES);

            VulkanUtils.crashIfFailure(device, VK10.vkCreatePipelineLayout(vkDevice, VkPipelineLayoutCreateInfo.calloc(stack).sType$Default().pSetLayouts(stack.longs(this.setLayout)).pPushConstantRanges(push), null, handle), "Failed to create the screen copy pipeline layout");
            this.pipelineLayout = handle.get(0);

            long vertex   = this.shader(stack, VERTEX, Shaderc.shaderc_vertex_shader, "screen_copy.vsh");
            long fragment = this.shader(stack, FRAGMENT, Shaderc.shaderc_fragment_shader, "screen_copy.fsh");

            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);

            stages.get(0).sType$Default().stage(VK10.VK_SHADER_STAGE_VERTEX_BIT).module(vertex).pName(stack.UTF8("main"));
            stages.get(1).sType$Default().stage(VK10.VK_SHADER_STAGE_FRAGMENT_BIT).module(fragment).pName(stack.UTF8("main"));

            VkPipelineColorBlendAttachmentState.Buffer blend     = VkPipelineColorBlendAttachmentState.calloc(1, stack).colorWriteMask(ALL_COLOR_COMPONENTS);
            VkPipelineRenderingCreateInfo              rendering = VkPipelineRenderingCreateInfo.calloc(stack).sType$Default().colorAttachmentCount(1).pColorAttachmentFormats(stack.ints(format));
            VkGraphicsPipelineCreateInfo.Buffer        info      = VkGraphicsPipelineCreateInfo.calloc(1, stack).sType$Default().pNext(rendering).pStages(stages)
                .pVertexInputState(VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default())
                .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST))
                .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
                .pRasterizationState(VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default().polygonMode(VK10.VK_POLYGON_MODE_FILL).cullMode(VK10.VK_CULL_MODE_NONE).frontFace(VK10.VK_FRONT_FACE_COUNTER_CLOCKWISE).lineWidth(1.0F))
                .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT))
                .pColorBlendState(VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blend))
                .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR)))
                .layout(this.pipelineLayout);

            VulkanUtils.crashIfFailure(device, VK10.vkCreateGraphicsPipelines(vkDevice, VK10.VK_NULL_HANDLE, info, null, handle), "Failed to create the screen copy pipeline");
            this.pipeline = handle.get(0);
            VK10.vkDestroyShaderModule(vkDevice, vertex, null);
            VK10.vkDestroyShaderModule(vkDevice, fragment, null);
        }
    }

    public long targetView(long image, int format) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo info   = VkImageViewCreateInfo.calloc(stack).sType$Default().image(image).viewType(VK10.VK_IMAGE_VIEW_TYPE_2D).format(format);
            LongBuffer            handle = stack.mallocLong(1);

            info.subresourceRange().aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT).baseMipLevel(0).levelCount(1).baseArrayLayer(0).layerCount(1);
            VulkanUtils.crashIfFailure(this.device, VK10.vkCreateImageView(this.device.vkDevice(), info, null, handle), "Failed to create a swapchain image view for the screen copy");

            return handle.get(0);
        }
    }

    public void destroyView(long view) {
        VK10.vkDestroyImageView(this.device.vkDevice(), view, null);
    }

    public void record(VkCommandBuffer commandBuffer, MemoryStack stack, long targetView, long sourceView, int width, int height) {
        VkRenderingAttachmentInfo.Buffer color = VkRenderingAttachmentInfo.calloc(1, stack).sType$Default().imageView(targetView).imageLayout(LAYOUT_COLOR_ATTACHMENT).loadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
        VkRenderingInfo                  info  = VkRenderingInfo.calloc(stack).sType$Default().layerCount(1).pColorAttachments(color);
        VkDescriptorImageInfo.Buffer     image = VkDescriptorImageInfo.calloc(1, stack).sampler(this.sampler).imageView(sourceView).imageLayout(LAYOUT_GENERAL);
        VkWriteDescriptorSet.Buffer      write = VkWriteDescriptorSet.calloc(1, stack).sType$Default().dstBinding(0).descriptorCount(1).descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).pImageInfo(image);

        info.renderArea().extent().set(width, height);
        KHRDynamicRendering.vkCmdBeginRenderingKHR(commandBuffer, info);
        VK10.vkCmdBindPipeline(commandBuffer, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, this.pipeline);
        VK10.vkCmdSetViewport(commandBuffer, 0, VkViewport.calloc(1, stack).width(width).height(height).minDepth(0.0F).maxDepth(1.0F));
        VK10.vkCmdSetScissor(commandBuffer, 0, VkRect2D.calloc(1, stack).extent(extent -> extent.set(width, height)));
        KHRPushDescriptor.vkCmdPushDescriptorSetKHR(commandBuffer, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, this.pipelineLayout, 0, write);
        VK10.vkCmdPushConstants(commandBuffer, this.pipelineLayout, VK10.VK_SHADER_STAGE_FRAGMENT_BIT, 0, stack.ints(height - 1));
        VK10.vkCmdDraw(commandBuffer, 3, 1, 0, 0);
        KHRDynamicRendering.vkCmdEndRenderingKHR(commandBuffer);
    }

    public void close() {
        VkDevice vkDevice = this.device.vkDevice();

        VK10.vkDestroyPipeline(vkDevice, this.pipeline, null);
        VK10.vkDestroyPipelineLayout(vkDevice, this.pipelineLayout, null);
        VK10.vkDestroyDescriptorSetLayout(vkDevice, this.setLayout, null);
        VK10.vkDestroySampler(vkDevice, this.sampler, null);
    }

    private long shader(MemoryStack stack, String source, int kind, String name) {
        long compiler = Shaderc.shaderc_compiler_initialize();

        if (compiler == 0L)
            throw new IllegalStateException("Shaderc could not start for the screen copy shaders");

        long result = Shaderc.shaderc_compile_into_spv(compiler, source, kind, name, "main", 0L);

        try {
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success)
                throw new IllegalStateException("Compiling " + name + " failed: " + Shaderc.shaderc_result_get_error_message(result));

            ByteBuffer code   = Shaderc.shaderc_result_get_bytes(result);
            LongBuffer handle = stack.mallocLong(1);

            if (code == null)
                throw new IllegalStateException("Compiling " + name + " returned no SPIR-V");

            VulkanUtils.crashIfFailure(this.device, VK10.vkCreateShaderModule(this.device.vkDevice(), VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(code), null, handle), "Failed to create the " + name + " module");

            return handle.get(0);
        } finally {
            Shaderc.shaderc_result_release(result);
            Shaderc.shaderc_compiler_release(compiler);
        }
    }

    public static boolean supports(int format) {
        return format == VK10.VK_FORMAT_B8G8R8A8_UNORM || format == VK10.VK_FORMAT_R8G8B8A8_UNORM;
    }
}
