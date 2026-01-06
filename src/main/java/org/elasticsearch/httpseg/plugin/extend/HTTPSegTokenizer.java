package org.elasticsearch.httpseg.plugin.extend;

/**
 * @author yida
 */

import org.apache.lucene.analysis.Tokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.analysis.tokenattributes.OffsetAttribute;
import org.apache.lucene.analysis.tokenattributes.PositionIncrementAttribute;
import org.apache.lucene.util.AttributeFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.List;

public class HTTPSegTokenizer extends Tokenizer {
    private Segmenter scanner;
    private BufferedReader bufferReader;
    private List<Token> tokenBuffer;
    private int tokenIndex;
    private int finalOffset;

    /**是否输出单字token*/
    private boolean outputSingleToken;

    /**是否输出调试信息*/
    private boolean logDebug;

    /**HanLP Server请求链接*/
    private String hanlpServerUrl;


    private final CharTermAttribute termAtt = addAttribute(CharTermAttribute.class);
    private final OffsetAttribute offsetAtt = addAttribute(OffsetAttribute.class);
    private final PositionIncrementAttribute posIncrAtt = addAttribute(PositionIncrementAttribute.class);

    public HTTPSegTokenizer(String hanlpServerUrl) {
        this(hanlpServerUrl, false);
    }

    public HTTPSegTokenizer(String hanlpServerUrl, boolean outputSingleToken) {
        this(hanlpServerUrl, outputSingleToken, false);
    }

    public HTTPSegTokenizer(String hanlpServerUrl, boolean outputSingleToken, boolean logDebug) {
        this.logDebug = logDebug;
        this.outputSingleToken = outputSingleToken;
        this.hanlpServerUrl = hanlpServerUrl;
        this.scanner = new Segmenter();
    }

    public HTTPSegTokenizer(AttributeFactory factory, String hanlpServerUrl) {
        this(factory, hanlpServerUrl, false);
    }

    public HTTPSegTokenizer(AttributeFactory factory, String hanlpServerUrl, boolean outputSingleToken) {
        this(factory, hanlpServerUrl, outputSingleToken, false);
    }

    public HTTPSegTokenizer(AttributeFactory factory, String hanlpServerUrl, boolean outputSingleToken, boolean logDebug) {
        super(factory);
        this.logDebug = logDebug;
        this.outputSingleToken = outputSingleToken;
        this.hanlpServerUrl = hanlpServerUrl;
        this.scanner = new Segmenter();
    }

    @Override
    public final boolean incrementToken() throws IOException {
        if (bufferReader == null) {
            throw new IllegalStateException("must call reset before call incrementToken()");
        }
        clearAttributes();
        if (tokenBuffer == null || tokenIndex >= tokenBuffer.size()) {
            String line = bufferReader.readLine();
            if (line == null) {
                return false;
            }
            if (line.length() == 0) {
                return true;
            }
            line+="\n";
            while (bufferReader.ready()) {
                line += bufferReader.readLine();
                line+="\n";
            }
            try {
                tokenBuffer = scanner.tokenize(line, this.hanlpServerUrl, this.outputSingleToken, this.logDebug);
            } catch (Exception e) {
                e.printStackTrace();
            }
            tokenIndex = 0;
        }
        Token token = tokenBuffer.get(tokenIndex);
        termAtt.append(token.value);
        offsetAtt.setOffset(correctOffset(token.startPos),
                correctOffset(token.endPos));
        posIncrAtt.setPositionIncrement(1);
        tokenIndex += 1;
        finalOffset = correctOffset(token.endPos);
        return true;
    }

    @Override
    public void end() throws IOException {
        super.end();
        offsetAtt.setOffset(finalOffset +1,finalOffset+1);
    }

    @Override
    public void reset() throws IOException {
        super.reset();
        if (BufferedReader.class.isAssignableFrom(input.getClass())) {
            bufferReader = (BufferedReader) input;
        } else {
            bufferReader = new BufferedReader(this.input);
        }
        tokenIndex = 0;
        tokenBuffer = null;
    }
}
