package org.elasticsearch.httpseg.plugin.config;

import org.elasticsearch.env.Environment;
import org.elasticsearch.httpseg.plugin.utils.PropertiesUtils;
import org.elasticsearch.httpseg.plugin.utils.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class DefaultConfig implements Configuration {
    private static final String CORE_CONFIG_PATH = "config/core-config.properties";

    //配置属性——是否启用日志的调试模式
    private static final String ENABLE_LOG_DEBUG = "enable_log_debug";

    //配置属性——是否启用token单字输出
    private static final String ENABLE_OUTPUT_SINGLE_TOKEN = "enable_output_single_token";

    //配置属性——hanlp-server访问地址
    private static final String HANLP_SERVER_URL = "hanlp_server_url";

    private boolean logDebug;
    private boolean outputSingleToken;
    private String hanlpServerUrl;

    private Map<String, String> configMap;

    private DefaultConfig(Environment environment) {
        loadCoreConfig(environment);

        this.setHanLPServerURL();
        this.enableLogDebug();
        this.enableOutputSingleToken();
    }

    private DefaultConfig(String coreConfigFilePath) {
        loadCoreConfig(coreConfigFilePath);

        this.setHanLPServerURL();
        this.enableLogDebug();
        this.enableOutputSingleToken();
    }

    public static Configuration getInstance() {
        return DefaultConfig.getInstance((Environment)null);
    }

    public static Configuration getInstance(Environment environment) {
        return new DefaultConfig(environment);
    }

    public static Configuration getInstance(String coreConfigFilePath) {
        return new DefaultConfig(coreConfigFilePath);
    }


    private void loadCoreConfig() {
        loadCoreConfig((Environment)null);
    }

    private void loadCoreConfig(Environment environment) {
        String coreConfigFilePath = CORE_CONFIG_PATH;
        if(null != environment) {
            Path configPath = environment.pluginsDir().resolve("es-hanlp/config/core-config.properties");
            if (Files.exists(configPath) && Files.isRegularFile(configPath)) {
                coreConfigFilePath = configPath.toAbsolutePath().toString();
                coreConfigFilePath = StringUtils.replaceBackSlash(coreConfigFilePath);
            }
        }
        this.configMap = PropertiesUtils.loadProperties(coreConfigFilePath);
    }

    private void loadCoreConfig(String coreConfigFilePath) {
        this.configMap = PropertiesUtils.loadProperties(coreConfigFilePath);
    }


    @Override
    public void setHanLPServerURL() {
        String hanlpServerURL = this.configMap.get(HANLP_SERVER_URL);
        if (null == hanlpServerURL || "".equalsIgnoreCase(hanlpServerURL)) {
            throw new IllegalArgumentException("The hanlp-server address cannot be empty or null.");
        } else {
            this.hanlpServerUrl = hanlpServerURL;
        }
    }

    @Override
    public String getHanLPServerURL() {
        return this.hanlpServerUrl;
    }



    @Override
    public void enableOutputSingleToken() {
        String enableOutputSingleToken = this.configMap.get(ENABLE_OUTPUT_SINGLE_TOKEN);
        this.outputSingleToken = (null != enableOutputSingleToken && !"".equals(enableOutputSingleToken) &&
                ("true".equalsIgnoreCase(enableOutputSingleToken) || "yes".equalsIgnoreCase(enableOutputSingleToken) ||
                        "on".equalsIgnoreCase(enableOutputSingleToken) || "ok".equalsIgnoreCase(enableOutputSingleToken) ||
                        "1".equalsIgnoreCase(enableOutputSingleToken)));
    }

    @Override
    public void enableLogDebug() {
        String enableLogDebug = this.configMap.get(ENABLE_LOG_DEBUG);
        this.logDebug = (null != enableLogDebug && !"".equals(enableLogDebug) &&
                ("true".equalsIgnoreCase(enableLogDebug) || "yes".equalsIgnoreCase(enableLogDebug) ||
                        "on".equalsIgnoreCase(enableLogDebug) || "ok".equalsIgnoreCase(enableLogDebug) ||
                        "1".equalsIgnoreCase(enableLogDebug)));
    }

    @Override
    public boolean isOutputSingleToken() {
        return this.outputSingleToken;
    }

    @Override
    public boolean isLogDebug() {
        return this.logDebug;
    }
}
