package org.elasticsearch.httpseg.plugin.extend;

/**
 * @author yida
 */
import org.apache.lucene.analysis.Tokenizer;
import org.elasticsearch.common.settings.Settings;
import org.elasticsearch.env.Environment;
import org.elasticsearch.httpseg.plugin.config.Configuration;
import org.elasticsearch.httpseg.plugin.config.DefaultConfig;
import org.elasticsearch.index.IndexSettings;
import org.elasticsearch.index.analysis.AbstractTokenizerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HTTPSegTokenizerFactory extends AbstractTokenizerFactory {
    private static final Logger logger = LoggerFactory.getLogger(HTTPSegTokenizerFactory.class);

    /**是否输出单字token*/
    private boolean outputSingleToken;

    /**是否输出调试信息*/
    private boolean logDebug;

    /**HanLP Server请求链接*/
    private String hanlpServerUrl;

    private Environment environment;
    public HTTPSegTokenizerFactory(IndexSettings indexSettings,
                                   Environment environment,
                                   String tokenizerName,
                                   Settings settings){
        super(indexSettings, settings, tokenizerName);
        this.environment = environment;
        Configuration configuration = DefaultConfig.getInstance(this.environment);
        this.outputSingleToken = getConfigBooleanValue(settings, "enable_output_single_token", configuration.isOutputSingleToken());
        this.logDebug = getConfigBooleanValue(settings, "enable_log_debug", configuration.isLogDebug());
        this.hanlpServerUrl = configuration.getHanLPServerURL();
        logger.info("[HTTPSegTokenizerFactory]enableOutputSingleTokenValue:{},enableLogDebugValue:{}, hanlpServerUrl:{}",
                this.outputSingleToken, this.logDebug, this.hanlpServerUrl);
    }

    @Override
    public Tokenizer create() {
        return new HTTPSegTokenizer(this.hanlpServerUrl, this.outputSingleToken, this.logDebug);
    }

    public static HTTPSegTokenizerFactory getHTTPSegTokenizerFactory(IndexSettings indexSettings, Environment env,
                                                                     String tokenizerName, Settings settings) {
        HTTPSegTokenizerFactory tokenizerFactory = new HTTPSegTokenizerFactory(indexSettings, env, tokenizerName, settings);
        return tokenizerFactory;
    }

    public static HTTPSegTokenizerFactory getHTTPSegTokenizerWithSingleTokenFactory(IndexSettings indexSettings, Environment env,
                                                                                    String tokenizerName, Settings settings) {
        HTTPSegTokenizerFactory tokenizerFactory = new HTTPSegTokenizerFactory(indexSettings, env, tokenizerName, settings).setOutputSingleToken(true);
        return tokenizerFactory;
    }

    public HTTPSegTokenizerFactory setOutputSingleToken(boolean outputSingleToken) {
        this.outputSingleToken = outputSingleToken;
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
