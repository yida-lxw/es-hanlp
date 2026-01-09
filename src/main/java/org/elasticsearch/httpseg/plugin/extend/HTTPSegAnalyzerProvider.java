package org.elasticsearch.httpseg.plugin.extend;

/**
 * @author yida
 */

import org.apache.lucene.analysis.Analyzer;
import org.elasticsearch.common.settings.Settings;
import org.elasticsearch.env.Environment;
import org.elasticsearch.httpseg.plugin.config.Configuration;
import org.elasticsearch.httpseg.plugin.config.DefaultConfig;
import org.elasticsearch.index.IndexSettings;
import org.elasticsearch.index.analysis.AbstractIndexAnalyzerProvider;
import org.elasticsearch.index.analysis.AnalyzerProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HTTPSegAnalyzerProvider extends AbstractIndexAnalyzerProvider<HTTPSegAnalyzer> {
    private static final Logger logger = LoggerFactory.getLogger(HTTPSegAnalyzerProvider.class);

    private String tokenizerName;

    private final HTTPSegAnalyzer httpSegAnalyzer;

    public HTTPSegAnalyzerProvider(IndexSettings indexSettings,
                                   Environment environment,
                                   String tokenizerName,
                                   Settings settings) {
        super(tokenizerName);
        this.tokenizerName = tokenizerName;
        Configuration configuration = DefaultConfig.getInstance(environment);
        boolean enableOutputSingleTokenValue = getConfigBooleanValue(settings, "enable_output_single_token", configuration.isOutputSingleToken());
        boolean enableLogDebugValue = getConfigBooleanValue(settings, "enable_log_debug", configuration.isLogDebug());
        String hanlpServerUrl = configuration.getHanLPServerURL();
        logger.info("[HTTPSegAnalyzerProvider]enableOutputSingleTokenValue:{},enableLogDebugValue:{}, hanlpServerUrl:{}",
                enableOutputSingleTokenValue, enableLogDebugValue, hanlpServerUrl);
        this.httpSegAnalyzer = new HTTPSegAnalyzer(hanlpServerUrl, enableOutputSingleTokenValue, enableLogDebugValue);
    }

    @Override
    public HTTPSegAnalyzer get() {
        return this.httpSegAnalyzer;
    }

    public static AnalyzerProvider<? extends Analyzer> getHTTPSegAnalyzerProvider(IndexSettings indexSettings,
                                                                                  Environment env, String s, Settings settings) {
        HTTPSegAnalyzerProvider httpsegAnalyzerProvider = new HTTPSegAnalyzerProvider(indexSettings, env, s, settings);
        return httpsegAnalyzerProvider;
    }

    public static AnalyzerProvider<? extends Analyzer> getHTTPSegAnalyzerWithSingleTokenProvider(IndexSettings indexSettings,
                                                                                  Environment env, String s, Settings settings) {
        HTTPSegAnalyzerProvider httpsegAnalyzerProvider = new HTTPSegAnalyzerProvider(indexSettings, env, s, settings);
        httpsegAnalyzerProvider.setOutputSingleToken(true);
        return httpsegAnalyzerProvider;
    }

    public HTTPSegAnalyzerProvider setOutputSingleToken(boolean outputSingleToken) {
        this.httpSegAnalyzer.setOutputSingleToken(outputSingleToken);
        return this;
    }

    private boolean getConfigBooleanValue(Settings settings, String key, boolean defaultValue) {
        boolean hasValue = settings.hasValue(key);
        if(!hasValue) {
            return defaultValue;
        }
        return settings.getAsBoolean(key, defaultValue);
    }
}
