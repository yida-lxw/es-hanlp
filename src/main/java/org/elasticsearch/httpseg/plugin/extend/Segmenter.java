package org.elasticsearch.httpseg.plugin.extend;

/**
 * @author yida
 */

import com.google.gson.reflect.TypeToken;
import org.elasticsearch.httpseg.plugin.utils.GsonUtils;
import org.elasticsearch.httpseg.plugin.utils.HttpClientUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Segmenter {
    private static final Logger logger = LoggerFactory.getLogger(Segmenter.class);

    public Segmenter() {}

    public List<Token> tokenize(String sentence, String hanlpServerUrl, boolean outputSingleToken, boolean logDebug) {
        List<Token> tokens = new ArrayList<Token>();
        Map<String, String> requestParamMap = new HashMap<>();
        requestParamMap.put("output_single_token", String.valueOf(outputSingleToken));
        requestParamMap.put("sentence", sentence);
        String jsonParam = GsonUtils.getInstance().toJSONString(requestParamMap);
        if (logDebug) {
            logger.info("request json parameter:{}", jsonParam);
        }
        String result = post(hanlpServerUrl, requestParamMap);
        if (logDebug) {
            logger.info("response json data:{}", result);
        }
        Map<String, Object> responseMap = GsonUtils.getInstance().jsonStr2Map(result,  new TypeToken<Map<String, Object>>(){});
        List<Map<String, Object>> dataMap = (List<Map<String, Object>>) responseMap.get("data");
        for (int i = 0; i < dataMap.size(); i++) {
            Map<String, Object> item = dataMap.get(i);
            String word = item.get("word").toString();
            int start = Integer.valueOf(item.get("start").toString());
            int end = Integer.valueOf(item.get("end").toString());
            tokens.add(new Token(word, "w", start, end));
        }
        return tokens;
    }

    public static String post(String requestURL, Map<String, String> requestParamMap) {
        String responseResult = HttpClientUtils.sendPost(requestURL, requestParamMap);
        return responseResult;
    }
}
