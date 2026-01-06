package org.elasticsearch.httpseg.plugin.config;

public interface Configuration {
    void setHanLPServerURL();

    String getHanLPServerURL();

    boolean isOutputSingleToken();

    boolean isLogDebug();

    void enableOutputSingleToken();

    void enableLogDebug();


}
