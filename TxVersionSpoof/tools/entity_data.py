import pathlib
import re
import sys

DEFINE     = re.compile(r"EntityDataAccessor<[^;=]*>\s+(\w+)\s*=\s*SynchedEntityData\.defineId\(\s*(?:\w+\.)*(\w+)\.class\s*,\s*EntityDataSerializers\.(\w+)\s*\)", re.S)
CLASS      = re.compile(r"^\s*(?:public |protected |private )?(?:static )?(?:abstract |final |sealed |non-sealed )*class (\w+)(?:<[^{]*?>)?(?:\s+extends\s+(?:\w+\.)*(\w+))?", re.M)
REGISTER   = re.compile(r"EntityType<(?:\w+\.)*(\w+)>\s+\w+\s*=\s*register\(\s*(?:\"(\w+)\"|EntityTypeIds\.(\w+))", re.S)
SERIALIZER = re.compile(r"registerSerializer\((\w+)\)")
TYPE_ID    = re.compile(r"ResourceKey<EntityType<\?>>\s+(\w+)\s*=\s*create\(\"(\w+)\"\)")


def scan(root):
    defines = {}
    parents = {}

    for path in pathlib.Path(root, "net/minecraft/world/entity").rglob("*.java"):
        text  = path.read_text(encoding="utf-8", errors="replace")
        found = DEFINE.findall(text)

        for name, parent in CLASS.findall(text):
            if parent:
                parents[name] = parent

            defines[name] = [(field, serializer) for field, owner, serializer in found if owner == name]

    entity   = pathlib.Path(root, "net/minecraft/world/entity")
    ids      = entity / "EntityTypeIds.java"
    names    = dict(TYPE_ID.findall(ids.read_text(encoding="utf-8"))) if ids.exists() else {}
    register = entity / "EntityTypes.java" if (entity / "EntityTypes.java").exists() else entity / "EntityType.java"
    types    = [(clazz, literal or names[constant]) for clazz, literal, constant in REGISTER.findall(register.read_text(encoding="utf-8"))]

    return defines, parents, types


def chain(name, parents):
    result = []

    while name in parents:
        result.append(name)
        name = parents[name]

    if name == "Entity":
        result.append(name)

    return list(reversed(result))


def layout(name, defines, parents):
    items = []

    for owner in chain(name, parents):
        items.extend((owner, field, serializer) for field, serializer in defines.get(owner, []))

    return items


def layouts(root):
    defines, parents, types = scan(root)

    return {f"minecraft:{entity}": layout(clazz, defines, parents) for clazz, entity in types}


def main():
    if len(sys.argv) != 4:
        raise SystemExit("usage: entity_data.py <legacy sources> <current sources> <output dir>")

    output      = pathlib.Path(sys.argv[3])
    serializers = SERIALIZER.findall(pathlib.Path(sys.argv[1], "net/minecraft/network/syncher/EntityDataSerializers.java").read_text(encoding="utf-8"))

    legacy  = layouts(sys.argv[1])
    current = layouts(sys.argv[2])
    lines   = []

    for entity, items in legacy.items():
        indices = {field: (index, serializer) for index, (_, field, serializer) in enumerate(current[entity])}
        mapping = []

        for index, (owner, field, serializer) in enumerate(items):
            if field not in indices:
                mapping.append(-1)
                continue

            current_index, current_serializer = indices[field]

            if current_serializer != serializer:
                raise SystemExit(f"{entity} {owner}.{field} changed serializer {serializer} -> {current_serializer}")

            mapping.append(current_index)

        if mapping != list(range(len(items))):
            lines.append(entity + " " + " ".join(map(str, mapping)))

    (output / "entity_data.txt").write_text("".join(line + "\n" for line in lines), encoding="utf-8")
    (output / "entity_data_serializers.txt").write_text("".join(name + "\n" for name in serializers), encoding="utf-8")


main()
