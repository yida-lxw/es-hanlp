package org.elasticsearch.httpseg.plugin.extend;

/**
 * @author yida
 */

import org.apache.lucene.analysis.Analyzer;

public class HTTPSegAnalyzer extends Analyzer {

    /**是否输出单字token*/
    private boolean outputSingleToken;

    /**是否输出调试信息*/
    private boolean logDebug;

    /**HanLP Server请求链接*/
    private String hanlpServerUrl;

    public HTTPSegAnalyzer(String hanlpServerUrl) {
        this(hanlpServerUrl, false);
    }

    public HTTPSegAnalyzer(String hanlpServerUrl, boolean outputSingleToken) {
        this(hanlpServerUrl, outputSingleToken, false);
    }

    public HTTPSegAnalyzer(String hanlpServerUrl, boolean outputSingleToken, boolean logDebug) {
        this.outputSingleToken = outputSingleToken;
        this.logDebug = logDebug;
        this.hanlpServerUrl = hanlpServerUrl;
    }

    public HTTPSegAnalyzer(ReuseStrategy reuseStrategy, String hanlpServerUrl) {
        this(reuseStrategy, hanlpServerUrl, false);
    }

    public HTTPSegAnalyzer(ReuseStrategy reuseStrategy, String hanlpServerUrl, boolean outputSingleToken) {
        this(reuseStrategy, hanlpServerUrl, outputSingleToken, false);
    }

    public HTTPSegAnalyzer(ReuseStrategy reuseStrategy, String hanlpServerUrl, boolean outputSingleToken, boolean logDebug) {
        super(reuseStrategy);
        this.outputSingleToken = outputSingleToken;
        this.logDebug = logDebug;
        this.hanlpServerUrl = hanlpServerUrl;
    }

    @Override
    protected TokenStreamComponents createComponents(String filedName) {
        HTTPSegTokenizer httpsegtokenizer = new HTTPSegTokenizer(this.hanlpServerUrl, this.outputSingleToken, this.logDebug);
        return new TokenStreamComponents(httpsegtokenizer);
    }

    public void setOutputSingleToken(boolean outputSingleToken) {
        this.outputSingleToken = outputSingleToken;
    }
}
