package org.elasticsearch.httpseg.plugin;

import org.apache.lucene.analysis.Analyzer;
import org.elasticsearch.httpseg.plugin.config.Configuration;
import org.elasticsearch.httpseg.plugin.config.DefaultConfig;
import org.elasticsearch.httpseg.plugin.extend.HTTPSegAnalyzer;

import org.elasticsearch.httpseg.plugin.extend.Segmenter;
import org.elasticsearch.httpseg.plugin.utils.AnalyzerUtils;
import org.junit.Test;

/**
 * @author yida
 */
public class HTTPSegAnalyzerTest {

    @Test
    public void testAnalyzer() throws Exception {
        String analyzerText = "1月3日，我国外交部回应美军事打击委内瑞拉。中方对美方悍然对一个主权国家使用武力并对一国总统动手深表震惊，予以强烈谴责。我们敦促美方遵守国际法及联合国宪章宗旨和原则，停止侵犯别国的主权安全。";
        Configuration configuration = DefaultConfig.getInstance();
        Analyzer analyzer = new HTTPSegAnalyzer(configuration.getHanLPServerURL(), configuration.isOutputSingleToken(), configuration.isLogDebug());
        AnalyzerUtils.displayTokens(analyzer, analyzerText);

        //后面3次会命中缓存
        AnalyzerUtils.displayTokens(analyzer, analyzerText);
        AnalyzerUtils.displayTokens(analyzer, analyzerText);
        AnalyzerUtils.displayTokens(analyzer, analyzerText);
    }

}
