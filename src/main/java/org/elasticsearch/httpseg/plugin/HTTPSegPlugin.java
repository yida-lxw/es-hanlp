package org.elasticsearch.httpseg.plugin;

import org.apache.lucene.analysis.Analyzer;
import org.elasticsearch.httpseg.plugin.extend.HTTPSegAnalyzerProvider;
import org.elasticsearch.httpseg.plugin.extend.HTTPSegTokenizerFactory;
import org.elasticsearch.index.analysis.AnalyzerProvider;
import org.elasticsearch.index.analysis.TokenizerFactory;
import org.elasticsearch.indices.analysis.AnalysisModule;
import org.elasticsearch.plugins.AnalysisPlugin;
import org.elasticsearch.plugins.Plugin;

import java.util.HashMap;
import java.util.Map;

/**
 * @author yida
 */

public class HTTPSegPlugin extends Plugin implements AnalysisPlugin {
    public static String PLUGIN_NAME = "es-hanlp";

    public HTTPSegPlugin() {
        super();
    }

    @Override
    public Map<String,AnalysisModule.AnalysisProvider<TokenizerFactory>> getTokenizers() {
        Map<String, AnalysisModule.AnalysisProvider<TokenizerFactory>> extra = new HashMap<>();
        extra.put("hanlp-tokenizer", HTTPSegTokenizerFactory::getHTTPSegTokenizerFactory);
        extra.put("hanlp-tokenizer-with-single-token", HTTPSegTokenizerFactory::getHTTPSegTokenizerWithSingleTokenFactory);
        return extra;
    }

    @Override
    public Map<String,AnalysisModule.AnalysisProvider<AnalyzerProvider<? extends Analyzer>>> getAnalyzers() {
        Map<String, AnalysisModule.AnalysisProvider<AnalyzerProvider<? extends Analyzer>>> extra = new HashMap<>();
        extra.put("hanlp-analyzer", HTTPSegAnalyzerProvider::getHTTPSegAnalyzerProvider);
        extra.put("hanlp-analyzer-with-single-token", HTTPSegAnalyzerProvider::getHTTPSegAnalyzerWithSingleTokenProvider);
        return extra;
    }
}
