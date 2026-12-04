package com.teslicek.txoptimizations;

import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AsyncAppender;
import org.apache.logging.log4j.core.config.AppenderRef;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

public final class BackgroundLog {

    private BackgroundLog() {
    }

    public static void start() {
        LoggerContext     context       = (LoggerContext) LogManager.getContext(false);
        Configuration     configuration = context.getConfiguration();
        LoggerConfig      root          = configuration.getRootLogger();
        List<AppenderRef> appenders     = root.getAppenderRefs();
        AsyncAppender     background    = new AsyncAppender.Builder<>().setName("TxOptimizations Log").setConfiguration(configuration).setAppenderRefs(appenders.toArray(AppenderRef[]::new)).build();

        background.start();
        configuration.addAppender(background);
        root.addAppender(background, null, null);

        for (AppenderRef appender : appenders)
            root.removeAppender(appender.getRef());

        context.updateLoggers();
    }
}
