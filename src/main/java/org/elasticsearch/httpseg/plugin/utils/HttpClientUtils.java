package org.elasticsearch.httpseg.plugin.utils;

import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.NameValuePair;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.config.Registry;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.conn.socket.ConnectionSocketFactory;
import org.apache.http.conn.socket.PlainConnectionSocketFactory;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.conn.ssl.SSLContexts;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.entity.mime.HttpMultipartMode;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.entity.mime.content.ByteArrayBody;
import org.apache.http.entity.mime.content.FileBody;
import org.apache.http.entity.mime.content.StringBody;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.apache.http.message.BasicHeader;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.elasticsearch.httpseg.plugin.constant.Constant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.charset.Charset;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @author yida
 * @package com.wdph.core.utils
 * @date 2023-12-07 08:47
 * @description HttpClient工具类
 */
public class HttpClientUtils {
    private static final Logger log = LoggerFactory.getLogger(HttpClientUtils.class);

    public static void main(String[] args) {
        int bufferSize = 1024 * 1024 * 10;
        String remoteRequestUrl = "https://www.apache.org/dyn/closer.lua/solr/solr/9.7.0/solr-9.7.0.tgz?action=download";
        String targetSavePath = "F:/tmp/20240920/";
        String targetFileName = "solr-9.7.0.tar.gz";
        downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, bufferSize);
    }

    private static final int MAX_TOTAL_CONN = 100;
    private static final int MAX_CONN_PER_HOST = 50;
    private static final int SOCKET_TIMEOUT = 30000;
    private static final int CONNECTION_TIMEOUT = 5000;
    private static final int CONNECTION_MANAGER_TIMEOUT = 3000;

    /**
     * 每个分片50M(单位:bytes)
     */
    private final static long per_page_size = 1024L * 1024L * 50L;


    private static CloseableHttpClient httpclient;
    private static PoolingHttpClientConnectionManager connMrg;

    private static AtomicBoolean isInit = new AtomicBoolean(false);

    static {
        init();
        destroyByJvmExit();
    }

    private static void destroyByJvmExit() {
        Thread hook = new Thread(new Runnable() {
            public void run() {
                try {
                    httpclient.close();
                } catch (IOException e) {
                    log.error("Close the HttpClient instance as JVM exit.but occur exception.");
                }
            }
        });
        Runtime.getRuntime().addShutdownHook(hook);
    }

    private static void init() {
        if (isInit.get()) {
            return;
        }
        Registry<ConnectionSocketFactory> socketFactoryRegistry = RegistryBuilder.<ConnectionSocketFactory>create()
                .register("http", PlainConnectionSocketFactory.INSTANCE)
                .register("https", trustAllHttpsCertificates()).build();
        connMrg = new PoolingHttpClientConnectionManager(socketFactoryRegistry);
        connMrg.setValidateAfterInactivity(5000);
        connMrg.setMaxTotal(MAX_TOTAL_CONN);
        connMrg.setDefaultMaxPerRoute(MAX_CONN_PER_HOST);//每个路由基础的连接
        connMrg.closeIdleConnections(20, TimeUnit.SECONDS);
        RequestConfig defaultRequestConfig = RequestConfig.custom()
                .setConnectTimeout(CONNECTION_TIMEOUT)//设置连接超时时间，单位毫秒
                .setSocketTimeout(SOCKET_TIMEOUT)//请求获取数据的超时时间，单位毫秒
                .setConnectionRequestTimeout(CONNECTION_MANAGER_TIMEOUT)//设置从连接池获取连接超时时间，单位毫秒
                .build();
        try {
            SSLContext sslContext = SSLContexts.custom().loadTrustMaterial(null, (x509Certificates, authType) -> true).build();
            HostnameVerifier hostnameVerifier = NoopHostnameVerifier.INSTANCE;
            SSLConnectionSocketFactory sslConnectionSocketFactory = new SSLConnectionSocketFactory(sslContext, hostnameVerifier);
            httpclient = HttpClients.custom()
                    .setConnectionManager(connMrg)
                    .setDefaultRequestConfig(defaultRequestConfig)
                    .setSSLContext(sslContext)
                    .setSSLSocketFactory(sslConnectionSocketFactory)
                    .build();

            ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
            scheduler.scheduleAtFixedRate(() -> {
                connMrg.closeExpiredConnections();
            }, 30, 15, TimeUnit.SECONDS);
            isInit.getAndSet(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static SSLConnectionSocketFactory trustAllHttpsCertificates() {
        SSLConnectionSocketFactory socketFactory = null;
        TrustManager[] trustAllCerts = new TrustManager[1];
        TrustManager customTrustManager = new CustomTrustManager();
        trustAllCerts[0] = customTrustManager;
        SSLContext sslContext = null;
        try {
            sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAllCerts, null);
            socketFactory = new SSLConnectionSocketFactory(sslContext, NoopHostnameVerifier.INSTANCE);
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
        } catch (KeyManagementException e) {
            e.printStackTrace();
        }
        return socketFactory;
    }

    /**
     * @param url             请求地址
     * @param headers         请求头
     * @param jsonParam       JSON格式的请求参数
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, String jsonParam, Map<String, String> headers, String requestCharset, String responseCharset) {
        // 创建Client
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        // 创建HttpPost对象
        HttpPost httpPost = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost();
            httpPost.setURI(new URI(url));
            if (null == headers) {
                headers = new HashMap<>();
                headers.put("content-type", "application/json;charset=" + requestCharset);
            }
            putUpRequestHeader(httpPost, headers);
            if (null != jsonParam && jsonParam.length() > 0) {
                // 设置实体
                httpPost.setEntity(new StringEntity(jsonParam, requestCharset));
            }
            // 发送请求,返回响应对象
            response = client.execute(httpPost);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * @param url       请求地址
     * @param headers   请求头
     * @param jsonParam JSON格式的请求参数
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, Map<String, String> headers, String jsonParam) {
        return sendPostJSON(url, jsonParam, headers, null, null);
    }


    /**
     * @param url             请求地址
     * @param jsonParam       JSON格式的请求参数
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, String jsonParam, String requestCharset, String responseCharset) {
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        if (StringUtils.isEmpty(responseCharset)) {
            responseCharset = Constant.DEFAULT_CHARSET;
        }
        // 设置默认请求头
        Map<String, String> headers = new HashMap<>();
        headers.put("content-type", "application/json;charset=" + requestCharset);
        return sendPostJSON(url, jsonParam, headers, requestCharset, responseCharset);
    }

    /**
     * @param url             请求地址
     * @param headers         请求头
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, Map<String, String> headers, String requestCharset, String responseCharset) {
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        if (StringUtils.isEmpty(responseCharset)) {
            responseCharset = Constant.DEFAULT_CHARSET;
        }
        if (null == headers) {
            headers = new HashMap<>();
            headers.put("content-type", "application/json;charset=" + requestCharset);
        }
        headers.put("content-type", "application/json;charset=" + requestCharset);
        return sendPostJSON(url, (String) null, headers, requestCharset, responseCharset);
    }

    /**
     * @param url     请求地址
     * @param headers 请求头
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, Map<String, String> headers) {
        return sendPostJSON(url, headers, (String) null, (String) null);
    }

    /**
     * @param url       请求地址
     * @param jsonParam JSON格式的请求参数
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url, String jsonParam) {
        return sendPostJSON(url, jsonParam, (String) null, (String) null);
    }

    /**
     * @param url 请求地址
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPostJSON(String url) {
        return sendPostJSON(url, (String) null);
    }


    /**
     * @param url            请求地址
     * @param headers        请求头
     * @param params         表单参数
     * @param jsonParamName  json参数名称
     * @param jsonParam      json参数值
     * @param requestCharset 请求字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码(默认不关闭HttpResponse实例，你需要在当前方法外部自行关闭HttpResponse实例。 若忘记关闭HttpResponse实例，会导致文件句柄数泄漏。)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params,
                                                        String jsonParamName, String jsonParam,
                                                        Map<String, String> headers, String requestCharset) {
        // 创建Client
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        // 创建HttpPost对象
        HttpPost httpPost = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost(url);
            putUpRequestHeader(httpPost, headers);
            putUpRequestParameter(httpPost, params, jsonParamName, jsonParam, requestCharset);
            // 发送请求,返回响应对象
            response = client.execute(httpPost);
            return response;
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        }
        return null;
    }

    /**
     * @param url           请求地址
     * @param headers       请求头
     * @param params        表单参数
     * @param jsonParamName json参数名称
     * @param jsonParam     json参数值
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码(默认不关闭HttpResponse实例，你需要在当前方法外部自行关闭HttpResponse实例。 若忘记关闭HttpResponse实例，会导致文件句柄数泄漏。)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params,
                                                        String jsonParamName, String jsonParam,
                                                        Map<String, String> headers) {
        return sendPostRequest(url, params, jsonParamName, jsonParam, headers, null);
    }


    /**
     * @param url           请求地址
     * @param params        表单参数
     * @param jsonParamName json参数名称
     * @param jsonParam     json参数值
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码(默认不关闭HttpResponse实例，你需要在当前方法外部自行关闭HttpResponse实例。 若忘记关闭HttpResponse实例，会导致文件句柄数泄漏。)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params,
                                                        String jsonParamName, String jsonParam) {
        return sendPostRequest(url, params, jsonParamName, jsonParam, null);
    }


    /**
     * @param url             请求地址
     * @param headers         请求头
     * @param params          表单参数
     * @param jsonParamName   json参数名称
     * @param jsonParam       json参数值
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码
     */
    public static String sendPost(String url, Map<String, String> params,
                                  String jsonParamName, String jsonParam,
                                  Map<String, String> headers, String requestCharset, String responseCharset) {
        CloseableHttpResponse response = null;
        try {
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            response = HttpClientUtils.sendPostRequest(url, params, jsonParamName, jsonParam, headers, requestCharset);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * @param url            请求地址
     * @param headers        请求头
     * @param params         表单参数
     * @param jsonParamName  json参数名称
     * @param jsonParam      json参数值
     * @param requestCharset 请求字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码
     */
    public static String sendPost(String url, Map<String, String> params,
                                  String jsonParamName, String jsonParam,
                                  Map<String, String> headers, String requestCharset) {
        return sendPost(url, params, jsonParamName, jsonParam, headers, requestCharset, null);
    }

    /**
     * @param url           请求地址
     * @param headers       请求头
     * @param params        表单参数
     * @param jsonParamName json参数名称
     * @param jsonParam     json参数值
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码
     */
    public static String sendPost(String url, Map<String, String> params,
                                  String jsonParamName, String jsonParam,
                                  Map<String, String> headers) {
        return sendPost(url, params, jsonParamName, jsonParam, headers, null);
    }

    /**
     * @param url             请求地址
     * @param headers         请求头
     * @param params          请求参数
     * @param requestCharset  请求字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:发送post请求，请求数据默认使用UTF-8编码(默认不关闭HttpResponse实例，你需要在当前方法外部自行关闭HttpResponse实例。
     * 若忘记关闭HttpResponse实例，会导致文件句柄数泄漏。)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params, Map<String, String> headers, String requestCharset) {
        // 创建Client
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        // 创建HttpPost对象
        HttpPost httpPost = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost();
            httpPost.setURI(new URI(url));
            putUpRequestHeader(httpPost, headers);
            if (null != params && params.size() > 0) {
                putUpRequestParameter(httpPost, params, requestCharset);
            }
            // 发送请求,返回响应对象
            response = client.execute(httpPost);
            return response;
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        }
        return null;
    }

    /**
     * @param url     请求地址
     * @param headers 请求头
     * @param params  请求参数
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params, Map<String, String> headers) {
        return sendPostRequest(url, params, headers, null);
    }

    /**
     * @param url    请求地址
     * @param params 请求参数
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static CloseableHttpResponse sendPostRequest(String url, Map<String, String> params) {
        return sendPostRequest(url, params, null);
    }

    /**
     * @param url 请求地址
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static CloseableHttpResponse sendPostRequest(String url) {
        return sendPostRequest(url, null);
    }

    /**
     * @param url             请求地址
     * @param headers         请求头
     * @param params          请求实体
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static String sendPost(String url, Map<String, String> params, Map<String, String> headers, String requestCharset, String responseCharset) {
        CloseableHttpResponse response = null;
        try {
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            response = HttpClientUtils.sendPostRequest(url, params, headers, requestCharset);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * @param url     请求地址
     * @param headers 请求头
     * @param params  请求实体
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static String sendPost(String url, Map<String, String> params, Map<String, String> headers) {
        return sendPost(url, params, headers, (String) null, (String) null);
    }

    /**
     * @param url             请求地址
     * @param params          请求实体
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static String sendPost(String url, Map<String, String> params, String requestCharset, String responseCharset) {
        return sendPost(url, params, (Map<String, String>) null, requestCharset, responseCharset);
    }

    /**
     * @param url    请求地址
     * @param params 请求实体
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static String sendPost(String url, Map<String, String> params) {
        return sendPost(url, params, (String) null, (String) null);
    }

    /**
     * @param url             请求地址
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description:(发送post请求，请求数据默认使用UTF-8编码)
     */
    public static String sendPost(String url, String requestCharset, String responseCharset) {
        return sendPost(url, (Map<String, String>) null, requestCharset, responseCharset);
    }

    /**
     * @param url 请求地址
     * @return String
     * @throws
     * @Title: sendPost
     */
    public static String sendPost(String url) {
        return sendPost(url, (Map<String, String>) null);
    }


    /**
     * @param url             请求地址
     * @param params          请求参数
     * @param headerMap       请求头信息
     * @param requestCharset  请求字符集编码
     * @return String
     * @throws
     * @Title: sendGet
     * @Description: 发生Get请求(默认不关闭HttpResponse实例 ， 你需要在当前方法外部自行关闭HttpResponse实例 。
     *若忘记关闭HttpResponse实例 ， 会导致文件句柄数泄漏 。)
     */
    public static CloseableHttpResponse sendGetRequest(String url, Map<String, String> params, Map<String, String> headerMap, String requestCharset) {
        CloseableHttpResponse response = null;
        CloseableHttpClient client = httpclient;
        // 创建HttpGet
        HttpGet httpGet = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            // 创建uri
            URIBuilder builder = new URIBuilder(url, Charset.forName(requestCharset));
            URI uri = builder.build();
            httpGet = new HttpGet();
            httpGet.setURI(uri);

            putUpRequestHeader(httpGet, headerMap);

            // 封装请求参数
            putUpRequestParameter(httpGet, params, requestCharset);

            // 发送请求，返回响应对象
            response = client.execute(httpGet);
            return response;
        } catch (Exception e) {
            log.error("发送get请求失败", e);
        }
        return null;
    }

    /**
     * @param url       请求地址
     * @param params    请求参数
     * @param headerMap 请求头信息
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static CloseableHttpResponse sendGetRequest(String url, Map<String, String> params, Map<String, String> headerMap) {
        return sendGetRequest(url, params, headerMap, null);
    }

    /**
     * @param url    请求地址
     * @param params 请求参数
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static CloseableHttpResponse sendGetRequest(String url, Map<String, String> params) {
        return sendGetRequest(url, params, null);
    }

    /**
     * @param url 请求地址
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static CloseableHttpResponse sendGetRequest(String url) {
        return sendGetRequest(url, null);
    }

    /**
     * @param url             请求地址
     * @param params          请求参数
     * @param headerMap       请求头信息
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static String sendGet(String url, Map<String, String> params, Map<String, String> headerMap, String requestCharset, String responseCharset) {
        CloseableHttpResponse response = null;
        try {
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            // 发送请求，返回响应对象
            response = HttpClientUtils.sendGetRequest(url, params, headerMap, requestCharset);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("发送get请求失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * @param url       请求地址
     * @param params    请求参数
     * @param headerMap 请求头信息
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static String sendGet(String url, Map<String, String> params, Map<String, String> headerMap) {
        return sendGet(url, params, headerMap, (String) null, (String) null);
    }

    /**
     * @param url             请求地址
     * @param params          请求参数
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendGet
     * @Description:
     */
    public static String sendGet(String url, Map<String, String> params, String requestCharset, String responseCharset) {
        return sendGet(url, params, (Map<String, String>) null, requestCharset, responseCharset);
    }

    /**
     * @param url    请求地址
     * @param params 请求参数
     * @return String
     * @throws
     * @Title: sendGet
     * @Description:
     */
    public static String sendGet(String url, Map<String, String> params) {
        return sendGet(url, params, (String) null, (String) null);
    }


    /**
     * @param url             请求地址
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static String sendGet(String url, String requestCharset, String responseCharset) {
        return sendGet(url, (Map<String, String>) null, requestCharset, responseCharset);
    }

    /**
     * @param url 请求地址
     * @return String
     * @throws
     * @Title: sendGet
     */
    public static String sendGet(String url) {
        return sendGet(url, (String) null, (String) null);
    }

    /**
     * 发送POST请求-附带上传文件
     *
     * @param url
     * @param headers
     * @param params
     * @param requestCharset  请求字符集编码
     * @param responseCharset 响应字符集编码
     * @return
     */
    public static String sendPostWithFile(String url, Map<String, Object> params, Map<String, String> headers, String requestCharset, String responseCharset) {
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        HttpPost httpPost = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost(url);
            putUpRequestHeader(httpPost, headers);
            if (null != params && params.size() > 0) {
                //设置请求参数
                putUpRequestParameterWithFile(httpPost, params, requestCharset);
            }
            response = client.execute(httpPost);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("发送POST请求[附带文件上传]失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * 发送POST请求-附带上传文件
     *
     * @param url
     * @param headers
     * @param params
     * @return
     */
    public static String sendPostWithFile(String url, Map<String, Object> params, Map<String, String> headers) {
        return sendPostWithFile(url, params, headers, (String) null, (String) null);
    }

    /**
     * 发送POST请求-附带上传文件
     *
     * @param url
     * @param params
     * @return
     */
    public static String sendPostWithFile(String url, Map<String, Object> params) {
        return sendPostWithFile(url, params, (Map<String, String>) null);
    }


    /**
     * 发送Post请求
     *
     * @param url
     * @param parameterMap
     * @return
     */
    public static String post(String url, Map<String, String> parameterMap, Map<String, String> headerMap,
                              RequestConfig requestConfig, String requestCharset, String responseCharset) {
        // 创建Client
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        HttpPost httpPost = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            if (StringUtils.isEmpty(responseCharset)) {
                responseCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost();
            httpPost.setURI(new URI(url));
            setRequestConfig(httpPost, requestConfig);
            putUpRequestHeader(httpPost, headerMap);
            putUpRequestParameter(httpPost, parameterMap, requestCharset);
            response = client.execute(httpPost);
            return parseResponse(response, responseCharset);
        } catch (Exception e) {
            log.error("Send post request with url:[{}] and params:[{}], but occur exception.", url, GsonUtils.getInstance().toJSONString(parameterMap));
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
        }
        return null;
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @param requestCharset 请求字符集编码
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void download(String remoteFileUrl, String localFilePath, Map<String, String> params,
                                Map<String, String> headerMap, int bufferSize, String requestCharset) {
        if (null == localFilePath || localFilePath.length() <= 0) {
            return;
        }
        if (bufferSize <= 0) {
            bufferSize = Constant.DEFAULT_BUFFER_SIZE;
        }
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse httpResponse = null;
        // 创建HttpGet
        HttpGet httpGet = null;
        HttpEntity httpEntity = null;
        try {
            // 创建uri
            URIBuilder builder = new URIBuilder(remoteFileUrl, Charset.forName(requestCharset));
            URI uri = builder.build();
            httpGet = new HttpGet();
            httpGet.setURI(uri);

            putUpRequestHeader(httpGet, headerMap);

            // 封装参数
            putUpRequestParameter(httpGet, params, requestCharset);

            // 发送请求，返回响应对象
            httpResponse = client.execute(httpGet);
            httpEntity = httpResponse.getEntity();
            parseHttpEntity(localFilePath, remoteFileUrl, httpEntity, bufferSize, true, false);
        } catch (Exception e) {
            log.error("下载文件出现异常:{}", e.getMessage());
        } finally {
            try {
                if (httpResponse != null) {
                    httpResponse.close();
                }
            } catch (IOException e) {
            }
            if (null != httpEntity) {
                EntityUtils.consumeQuietly(httpEntity);
            }
        }
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @param requestCharset 请求字符集编码
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void download(String remoteFileUrl, String localFilePath, Map<String, String> params, Map<String, String> headerMap, String requestCharset) {
        download(remoteFileUrl, localFilePath, params, headerMap, Constant.DEFAULT_BUFFER_SIZE, requestCharset);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void download(String remoteFileUrl, String localFilePath, Map<String, String> params, Map<String, String> headerMap) {
        download(remoteFileUrl, localFilePath, params, headerMap, (String) null);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void download(String remoteFileUrl, String localFilePath, Map<String, String> params) {
        download(remoteFileUrl, localFilePath, params, null);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void download(String remoteFileUrl, String localFilePath) {
        download(remoteFileUrl, localFilePath, null);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @param requestCharset 请求字符集编码
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void downloadAsPost(String remoteFileUrl, String localFilePath, Map<String, String> params,
                                      Map<String, String> headerMap, int bufferSize, String requestCharset) {
        if (null == localFilePath || localFilePath.length() <= 0) {
            return;
        }
        if (bufferSize <= 0) {
            bufferSize = Constant.DEFAULT_BUFFER_SIZE;
        }
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse httpResponse = null;
        // 创建HttpPost
        HttpPost httpPost = null;
        try {
            httpPost = new HttpPost();
            httpPost.setURI(new URI(remoteFileUrl));
            putUpRequestHeader(httpPost, headerMap);
            putUpRequestParameter(httpPost, params, requestCharset);
            // 发送请求,返回响应对象
            httpResponse = client.execute(httpPost);
            HttpEntity httpEntity = httpResponse.getEntity();
            parseHttpEntity(localFilePath, remoteFileUrl, httpEntity, bufferSize, true, false);
        } catch (Exception e) {
            log.error("下载文件出现异常:{}", e.getMessage());
        } finally {
            try {
                if (httpResponse != null) {
                    httpResponse.close();
                }
            } catch (IOException e) {
            }
        }
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @param requestCharset 请求字符集编码
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void downloadAsPost(String remoteFileUrl, String localFilePath, Map<String, String> params,
                                      Map<String, String> headerMap, String requestCharset) {
        downloadAsPost(remoteFileUrl, localFilePath, params, headerMap, Constant.DEFAULT_BUFFER_SIZE, requestCharset);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @param headerMap
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void downloadAsPost(String remoteFileUrl, String localFilePath, Map<String, String> params, Map<String, String> headerMap) {
        downloadAsPost(remoteFileUrl, localFilePath, params, headerMap, (String) null);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @param params
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void downloadAsPost(String remoteFileUrl, String localFilePath, Map<String, String> params) {
        downloadAsPost(remoteFileUrl, localFilePath, params, null);
    }

    /**
     * @param remoteFileUrl
     * @param localFilePath
     * @description 下载文件
     * @author yida
     * @date 2024-09-19 17:00:08
     */
    public static void downloadAsPost(String remoteFileUrl, String localFilePath) {
        downloadAsPost(remoteFileUrl, localFilePath, null);
    }

    /**
     * @param localFilePath  待上传文件的本地路径
     * @param headers        请求头
     * @param params         请求实体
     * @param requestCharset 请求字符集编码
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName,
                                 Map<String, String> params, Map<String, String> headers, String requestCharset) {
        File localFile = new File(localFilePath);
        if (!localFile.exists()) {
            return false;
        }
        boolean uploadResult = false;
        // 创建Client
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse response = null;
        // 创建HttpPost对象
        HttpPost httpPost = null;
        HttpEntity httpEntity = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            httpPost = new HttpPost();
            httpPost.setURI(new URI(remoteServiceUrl));
            putUpRequestHeader(httpPost, headers);
            MultipartEntityBuilder multipartEntityBuilder = MultipartEntityBuilder.create();
            if (null != params && params.size() > 0) {
                for (Map.Entry<String, String> entry : params.entrySet()) {
                    String key = entry.getKey();
                    String val = entry.getValue();
                    StringBody stringBody = new StringBody(val, ContentType.create("text/plain", requestCharset));
                    multipartEntityBuilder.addPart(key, stringBody);
                }
            }
            FileBody fileBody = new FileBody(localFile);
            multipartEntityBuilder.addPart(formFileFieldName, fileBody);
            HttpEntity reqEntity = multipartEntityBuilder.build();
            httpPost.setEntity(reqEntity);
            response = client.execute(httpPost);
            httpEntity = response.getEntity();
            uploadResult = true;
        } catch (Exception e) {
            log.error("发送post请求失败", e);
        } finally {
            if (null != response) {
                try {
                    response.close();
                } catch (Exception e) {
                }
            }
            if (null != httpEntity) {
                EntityUtils.consumeQuietly(httpEntity);
            }
            return uploadResult;
        }
    }

    /**
     * @param localFilePath 待上传文件的本地路径
     * @param headers       请求头
     * @param params        请求实体
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName, Map<String, String> params, Map<String, String> headers) {
        return upload(localFilePath, remoteServiceUrl, formFileFieldName, params, headers, null);
    }

    /**
     * @param localFilePath 待上传文件的本地路径
     * @param params        请求实体
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName, Map<String, String> params, String encoding) {
        return upload(localFilePath, remoteServiceUrl, formFileFieldName, params, null, encoding);
    }

    /**
     * @param localFilePath 待上传文件的本地路径
     * @param params        请求实体
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName, Map<String, String> params) {
        return upload(localFilePath, remoteServiceUrl, formFileFieldName, params, (String) null);
    }

    /**
     * @param localFilePath 待上传文件的本地路径
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName, String encoding) {
        return upload(localFilePath, remoteServiceUrl, formFileFieldName, null, encoding);
    }

    /**
     * @param localFilePath 待上传文件的本地路径
     * @return String
     * @throws
     * @Title: sendPost
     * @Description: 上传文件
     */
    public static boolean upload(String localFilePath, String remoteServiceUrl, String formFileFieldName) {
        return upload(localFilePath, remoteServiceUrl, formFileFieldName, (String) null);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param paramsMap
     * @param headersMap
     * @param bufferSize
     * @param requestCharset   请求字符集编码
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 Map<String, String> paramsMap, Map<String, String> headersMap,
                                                 int bufferSize, String requestCharset) {
        if (null == targetSavePath || targetSavePath.isEmpty()) {
            return false;
        }
        if (null == targetFileName || targetFileName.isEmpty()) {
            return false;
        }
        targetSavePath = StringUtils.replaceBackSlash(targetSavePath);
        if (!targetSavePath.endsWith("/")) {
            targetSavePath = targetSavePath + "/";
        }
        String targetSaveFilePath = targetSavePath + targetFileName;
        long alreadyDownloadSize = 0L;
        File targetFile = new File(targetSaveFilePath);
        if (targetFile.exists()) {
            alreadyDownloadSize = targetFile.length();
        } else {
            File saveDir = new File(targetSavePath);
            if (!saveDir.exists()) {
                saveDir.mkdirs();
            }
            try {
                targetFile.createNewFile();
            } catch (Exception e) {
                log.error("create file:[{}] occur exception:\n{}.", targetSaveFilePath, e.getMessage());
                return false;
            }
        }

        boolean downloadResult = false;
        CloseableHttpClient client = httpclient;
        CloseableHttpResponse httpResponse = null;
        // 创建HttpGet
        HttpGet httpGet = null;
        HttpEntity httpEntity = null;
        try {
            if (StringUtils.isEmpty(requestCharset)) {
                requestCharset = Constant.DEFAULT_CHARSET;
            }
            // 创建uri
            URIBuilder builder = new URIBuilder(remoteRequestUrl, Charset.forName(requestCharset));
            // 封装参数
            if (paramsMap != null && paramsMap.size() > 0) {
                for (String key : paramsMap.keySet()) {
                    builder.addParameter(key, paramsMap.get(key));
                }
            }
            URI uri = builder.build();
            httpGet = new HttpGet();
            httpGet.setURI(uri);
            if (headersMap == null || headersMap.size() <= 0) {
                headersMap = new HashMap<>();
            }
            headersMap.put("range", "bytes=" + alreadyDownloadSize + "-");
            putUpRequestHeader(httpGet, headersMap);
            httpResponse = client.execute(httpGet);
            httpEntity = httpResponse.getEntity();
            parseHttpEntity(targetSaveFilePath, remoteRequestUrl, httpEntity, alreadyDownloadSize, bufferSize, true, true);
            downloadResult = true;
        } catch (Exception e) {
            log.error("As downloading file:{} occur exception:\n{}", remoteRequestUrl, e.getMessage());
        } finally {
            try {
                if (httpResponse != null) {
                    httpResponse.close();
                }
            } catch (IOException e) {
            }
            if (null != httpEntity) {
                EntityUtils.consumeQuietly(httpEntity);
            }
            return downloadResult;
        }
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param paramsMap
     * @param headersMap
     * @param requestCharset   请求字符集编码
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 Map<String, String> paramsMap, Map<String, String> headersMap, String requestCharset) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, paramsMap, headersMap,
                Constant.DEFAULT_BUFFER_SIZE, requestCharset);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param paramsMap
     * @param headersMap
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 Map<String, String> paramsMap, Map<String, String> headersMap) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, paramsMap, headersMap, (String) null);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param paramsMap
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 Map<String, String> paramsMap, int bufferSize) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, paramsMap, null, bufferSize, (String) null);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param paramsMap
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 Map<String, String> paramsMap) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, paramsMap, Constant.DEFAULT_BUFFER_SIZE);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @param bufferSize
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName,
                                                 int bufferSize) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, null, null, bufferSize, (String) null);
    }

    /**
     * @param remoteRequestUrl
     * @param targetSavePath
     * @param targetFileName
     * @return boolean
     * @description 断点下载文件
     * @author yida
     * @date 2024-09-20 09:52:07
     */
    public static boolean downloadSupportRecover(String remoteRequestUrl, String targetSavePath, String targetFileName) {
        return downloadSupportRecover(remoteRequestUrl, targetSavePath, targetFileName, Constant.DEFAULT_BUFFER_SIZE);
    }


    /**
     * 解析response
     *
     * @param response
     * @return
     * @throws Exception
     */
    public static String parseResponse(CloseableHttpResponse response) {
        return parseResponse(response, null);
    }

    /**
     * 解析response
     *
     * @param response
     * @return
     * @throws Exception
     */
    public static String parseResponse(CloseableHttpResponse response, String responseEncoding) {
        HttpEntity entity = null;
        try {
            if (response == null) {
                return null;
            }
            if (StringUtils.isEmpty(responseEncoding)) {
                responseEncoding = Constant.DEFAULT_CHARSET;
            }
            entity = response.getEntity();
            String result = EntityUtils.toString(entity, responseEncoding);
            return result;
        } catch (Exception e) {
            if (response != null) {
                EntityUtils.consumeQuietly(response.getEntity());
            }
            return null;
        } finally {
            if (null != entity) {
                try {
                    EntityUtils.consume(entity);
                } catch (IOException e) {
                }
            }
            if (null != response) {
                try {
                    response.close();
                } catch (IOException e) {
                }
            }
        }
    }

    /**
     * @param targetFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String targetFilePath, String remoteRequestUrl, HttpEntity httpEntity, long alreadyDownloadSize, int bufferSize, boolean appendWrite, boolean chunkDownload) {
        if (alreadyDownloadSize < 0L) {
            alreadyDownloadSize = 0L;
        }
        if (bufferSize <= 0) {
            bufferSize = Constant.DEFAULT_BUFFER_SIZE;
        }
        OutputStream outputStream = null;
        InputStream inputStream = null;
        try {
            inputStream = httpEntity.getContent();
            long unDownloadedLength = httpEntity.getContentLength();
            if (unDownloadedLength <= 0) {
                if (chunkDownload) {
                    log.error("待下载文件:[{}]的体积大小为零", remoteRequestUrl);
                    return;
                }
            }
            long totalFileSize = alreadyDownloadSize + unDownloadedLength;
            targetFilePath = StringUtils.replaceBackSlash(targetFilePath);
            String parentPath = targetFilePath.substring(0, targetFilePath.lastIndexOf("/"));
            File parentDir = new File(parentPath);
            if (!parentDir.exists()) {
                parentDir.mkdirs();
            }
            File file = new File(targetFilePath);
            if (!file.exists()) {
                file.createNewFile();
            }
            outputStream = new BufferedOutputStream(new FileOutputStream(file, appendWrite));
            byte[] buffer = new byte[bufferSize];
            int readLength = 0;
            while ((readLength = inputStream.read(buffer)) > 0) {
                byte[] bytes = new byte[readLength];
                System.arraycopy(buffer, 0, bytes, 0, readLength);
                outputStream.write(bytes);
                alreadyDownloadSize += readLength;
                // 下载进度
                BigDecimal alreadyDownloadSizeBigDecimal = new BigDecimal(String.valueOf(alreadyDownloadSize));
                BigDecimal totalFileSizeBigDecimal = new BigDecimal(String.valueOf(totalFileSize));
                BigDecimal downloadPercentBigDecimal = alreadyDownloadSizeBigDecimal.divide(totalFileSizeBigDecimal, 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));
                String downloadPercentText = downloadPercentBigDecimal.toPlainString();
                long currentMills = System.currentTimeMillis();
                if (currentMills % 1000 == 0) {
                    if (!chunkDownload) {
                        totalFileSize = alreadyDownloadSize;
                    }
                    log.info("Download status info:{},alreadyDownloadSize:{},totalFileSize:{}", downloadPercentText, alreadyDownloadSize, totalFileSize);
                }
            }
            outputStream.flush();
        } catch (Exception e) {
            log.error("As parsing HttpEntity occur exception:{}.", e.getMessage());
        } finally {
            try {
                if (inputStream != null) {
                    inputStream.close();
                }
            } catch (IOException e) {
            }
            try {
                if (outputStream != null) {
                    outputStream.close();
                }
            } catch (IOException e) {
            }
            if (null != httpEntity) {
                EntityUtils.consumeQuietly(httpEntity);
            }
        }
    }

    /**
     * @param targetFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String targetFilePath, String remoteRequestUrl, HttpEntity httpEntity, long alreadyDownloadSize, int bufferSize, boolean chunkDownload) {
        parseHttpEntity(targetFilePath, remoteRequestUrl, httpEntity, alreadyDownloadSize, bufferSize, alreadyDownloadSize > 0L, chunkDownload);
    }

    /**
     * @param targetFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String targetFilePath, String remoteRequestUrl, HttpEntity httpEntity, long alreadyDownloadSize, boolean chunkDownload) {
        parseHttpEntity(targetFilePath, remoteRequestUrl, httpEntity, alreadyDownloadSize, Constant.DEFAULT_BUFFER_SIZE, chunkDownload);
    }

    /**
     * @param targetFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String targetFilePath, String remoteRequestUrl, HttpEntity httpEntity, int bufferSize, boolean appendWrite, boolean chunkDownload) {
        parseHttpEntity(targetFilePath, remoteRequestUrl, httpEntity, 0L, bufferSize, appendWrite, chunkDownload);
    }

    /**
     * @param targetFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String targetFilePath, String remoteRequestUrl, HttpEntity httpEntity, boolean appendWrite, boolean chunkDownload) {
        parseHttpEntity(targetFilePath, remoteRequestUrl, httpEntity, Constant.DEFAULT_BUFFER_SIZE, appendWrite, chunkDownload);
    }

    /**
     * @param localFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String localFilePath, String remoteRequestUrl, HttpEntity httpEntity, int bufferSize, boolean chunkDownload) {
        parseHttpEntity(localFilePath, remoteRequestUrl, httpEntity, bufferSize, false, chunkDownload);
    }

    /**
     * @param localFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String localFilePath, String remoteRequestUrl, HttpEntity httpEntity, boolean chunkDownload) {
        parseHttpEntity(localFilePath, remoteRequestUrl, httpEntity, Constant.DEFAULT_BUFFER_SIZE, chunkDownload);
    }

    /**
     * @param localFilePath
     * @param httpEntity
     * @description 解析HttpEntity
     * @author yida
     * @date 2024-09-19 17:15:31
     */
    public static void parseHttpEntity(String localFilePath, String remoteRequestUrl, HttpEntity httpEntity) {
        parseHttpEntity(localFilePath, remoteRequestUrl, httpEntity, false);
    }

    public static String putUpRequestParameter(String getRequestURL, Map<String, String> parameterMap) {
        return putUpRequestParameter(getRequestURL, parameterMap, null);
    }

    public static String putUpRequestParameter(String getRequestURL, Map<String, String> parameterMap, String requestCharset) {
        if (null == parameterMap || parameterMap.size() <= 0) {
            return getRequestURL;
        }
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        List<NameValuePair> nameValuePairList = map2NameValuePair(parameterMap, requestCharset);
        try {
            String parameters = EntityUtils.toString(new UrlEncodedFormEntity(nameValuePairList, requestCharset));
            if (getRequestURL.endsWith("?")) {
                return getRequestURL + parameters;
            }
            return getRequestURL + "?" + parameters;
        } catch (Exception e) {
            log.error("put up the request parameters,but occur exception. post request url:[{}],parameter:{},charset:[{}]",
                    getRequestURL, GsonUtils.getInstance().toJSONString(parameterMap), requestCharset);
            return null;
        }
    }

    public static void putUpRequestParameter(HttpGet httpGet, Map<String, String> parameterMap) {
        putUpRequestParameter(httpGet, parameterMap, null);
    }

    public static void putUpRequestParameter(HttpGet httpGet, Map<String, String> parameterMap, String requestCharset) {
        if (null == parameterMap || parameterMap.size() <= 0) {
            return;
        }
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        List<NameValuePair> nameValuePairList = map2NameValuePair(parameterMap, requestCharset);
        try {
            String parameters = EntityUtils.toString(new UrlEncodedFormEntity(nameValuePairList, requestCharset));
            String requestUrl = httpGet.getURI().toString();
            httpGet.setURI(new URI(requestUrl + "?" + parameters));
        } catch (Exception e) {
            log.error("put up the request parameters,but occur exception. post request url:[{}],parameter:{},charset:[{}]",
                    httpGet.getURI().toString(), GsonUtils.getInstance().toJSONString(parameterMap), requestCharset);
        }
    }

    public static void putUpRequestParameterWithFile(HttpPost httpPost, Map<String, Object> parameterMap, String requestCharset) {
        MultipartEntityBuilder multipartEntityBuilder = MultipartEntityBuilder.create();
        for (Map.Entry<String, Object> entry : parameterMap.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof FileBody) {
                multipartEntityBuilder.addPart(key, (FileBody) value);
            } else if (value instanceof ByteArrayBody) {
                multipartEntityBuilder.addPart(key, (ByteArrayBody) value);
            } else if (value instanceof StringBody) {
                multipartEntityBuilder.addPart(key, (StringBody) value);
            } else {
                try {
                    multipartEntityBuilder.addPart(key, new StringBody(value.toString(), Constant.DEFAULT_MIME_TYPE_TEXT,
                            Charset.forName(requestCharset)));
                } catch (UnsupportedEncodingException e) {
                    log.error("charset[{}] was invalid, it maybe one of [utf8,gbk,gb2312].", requestCharset);
                }
            }
        }
        httpPost.setEntity(multipartEntityBuilder.build());
    }

    public static void putUpRequestParameter(HttpPost httpPost, Map<String, String> parameterMap) {
        putUpRequestParameter(httpPost, parameterMap, null);
    }


    public static void putUpRequestParameter(HttpPost httpPost, Map<String, String> parameterMap, String jsonParamName,
                                             String jsonParam, String requestCharset) {
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }
        MultipartEntityBuilder multipartEntityBuilder = MultipartEntityBuilder.create();
        multipartEntityBuilder.setMode(HttpMultipartMode.BROWSER_COMPATIBLE);
        if (null != parameterMap && parameterMap.size() > 0) {
            List<NameValuePair> nameValuePairList = map2NameValuePair(parameterMap, requestCharset);
            for (NameValuePair param : nameValuePairList) {
                multipartEntityBuilder = multipartEntityBuilder.addTextBody(param.getName(), param.getValue(), ContentType.TEXT_PLAIN);
            }
        }

        if (StringUtils.isNotEmpty(jsonParam) && StringUtils.isNotEmpty(jsonParamName)) {
            multipartEntityBuilder = multipartEntityBuilder.addTextBody(jsonParamName, jsonParam,
                    ContentType.create("application/json", Charset.forName(requestCharset)));
        }

        try {
            if ((null != parameterMap && parameterMap.size() > 0) || (StringUtils.isNotEmpty(jsonParam) && StringUtils.isNotEmpty(jsonParamName))) {
                HttpEntity multipart = multipartEntityBuilder.build();
                httpPost.setEntity(multipart);
            }
        } catch (Exception e) {
            log.error("put up the request parameters,but occur exception. post request url:[{}],parameter:{}, " +
                            "jsonParamName:{},jsonParam:{},requestCharset:[{}]",
                    httpPost.getURI().toString(), GsonUtils.getInstance().toJSONString(parameterMap), jsonParamName, jsonParam, requestCharset);
        }
    }

    public static void putUpRequestParameter(HttpPost httpPost, Map<String, String> parameterMap, String requestCharset) {
        if (null == parameterMap || parameterMap.size() <= 0) {
            return;
        }
        if (StringUtils.isEmpty(requestCharset)) {
            requestCharset = Constant.DEFAULT_CHARSET;
        }

        if (parameterMap != null && parameterMap.size() > 0) {
            MultipartEntityBuilder multipartEntityBuilder = MultipartEntityBuilder.create();
            for (String key : parameterMap.keySet()) {
                multipartEntityBuilder.addPart(key, new StringBody(parameterMap.get(key), ContentType.create("text/plain", requestCharset)));
            }
            try {
                HttpEntity reqEntity = multipartEntityBuilder.build();
                httpPost.setEntity(reqEntity);
            } catch (Exception e) {
                log.error("put up the request parameters,but occur exception. post request url:[{}],parameter:{},charset:[{}]",
                        httpPost.getURI().toString(), GsonUtils.getInstance().toJSONString(parameterMap), requestCharset);
            }
        }
    }

    public static void putUpRequestHeader(HttpPost httpPost, Map<String, String> headerMap) {
        if (null == headerMap || headerMap.size() <= 0) {
            return;
        }
        for (Map.Entry<String, String> entry : headerMap.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            httpPost.setHeader(key, value);
        }
    }

    public static void putUpRequestHeader(HttpPost httpPost, Header[] headerArray) {
        if (null == headerArray || headerArray.length <= 0) {
            return;
        }
        httpPost.setHeaders(headerArray);
    }

    public static void putUpRequestHeader(HttpGet httpGet, Map<String, String> headerMap) {
        if (null == headerMap || headerMap.size() <= 0) {
            return;
        }
        for (Map.Entry<String, String> entry : headerMap.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            httpGet.setHeader(key, value);
        }
    }

    public static void putUpRequestHeader(HttpGet httpGet, Header[] headerArray) {
        if (null == headerArray || headerArray.length <= 0) {
            return;
        }
        httpGet.setHeaders(headerArray);
    }

    public static void setHeader(HttpPost httpPost, Header header) {
        if (null == header) {
            return;
        }
        httpPost.setHeader(header);
    }

    public static void setHeader(HttpPost httpPost, String headerKey, String headerValue) {
        if (StringUtils.isEmpty(headerKey)) {
            return;
        }
        httpPost.setHeader(headerKey, headerValue);
    }

    public static void setHeader(HttpGet httpGet, Header header) {
        if (null == header) {
            return;
        }
        httpGet.setHeader(header);
    }

    public static void setHeader(HttpGet httpGet, String headerKey, String headerValue) {
        if (StringUtils.isEmpty(headerKey)) {
            return;
        }
        httpGet.setHeader(headerKey, headerValue);
    }

    /**
     * 根据header名称获取响应头信息(默认不关闭HttpResponse实例，你需要显式指定closeResponse=true,才会关闭HttpResponse实例，
     * 否则你需要在当前方法外部自行关闭HttpResponse实例。若忘记关闭HttpResponse实例，会导致文件句柄数泄漏。)
     *
     * @param response           HTTP响应对象
     * @param headerName         响应头名称
     * @param defaultHeaderValue 获取不到时返回的默认值
     * @return
     */
    public static String getHeaderValue(CloseableHttpResponse response, String headerName, String defaultHeaderValue,
                                        boolean closeResponse) {
        if (StringUtils.isEmpty(headerName)) {
            return defaultHeaderValue;
        }
        Header header = response.getFirstHeader(headerName);
        if (null == header) {
            return defaultHeaderValue;
        }
        String headerValue = header.getValue();
        if (StringUtils.isEmpty(headerValue)) {
            headerValue = defaultHeaderValue;
        }
        if (closeResponse) {
            try {
                response.close();
                EntityUtils.consumeQuietly(response.getEntity());
            } catch (IOException e) {
            }
        }
        return headerValue;
    }

    public static String getHeaderValue(CloseableHttpResponse response, String headerName, boolean closeResponse) {
        return getHeaderValue(response, headerName, null, closeResponse);
    }

    public static String getHeaderValue(CloseableHttpResponse response, String headerName) {
        return getHeaderValue(response, headerName, null, false);
    }

    public static List<NameValuePair> map2NameValuePair(Map<String, String> parameterMap, String charset) {
        if (null == parameterMap || parameterMap.size() <= 0) {
            return null;
        }
        List<NameValuePair> nameValuePairList = new ArrayList<>();
        for (Map.Entry<String, String> entry : parameterMap.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            //对中文参数进行编码，防止中文参数乱码
            val = URLUtils.encode(val, charset);
            NameValuePair nameValuePair = new BasicNameValuePair(key, val);
            nameValuePairList.add(nameValuePair);
        }
        return nameValuePairList;
    }

    public static Header[] map2HeaderArray(Map<String, String> headerMap, String charset) {
        if (null == headerMap || headerMap.size() <= 0) {
            return null;
        }
        if (StringUtils.isEmpty(charset)) {
            charset = Constant.DEFAULT_CHARSET;
        }
        Header[] headerArray = new Header[headerMap.size()];
        int index = 0;
        for (Map.Entry<String, String> entry : headerMap.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            //application/x-www-form-urlencoded;charset=utf-8
            if (Constant.CONTENT_TYPE_HEADER_KEY.equalsIgnoreCase(key)) {
                if (StringUtils.isNotEmpty(val) && !val.contains(";charset=")) {
                    val += ";charset=" + charset;
                }
            }
            Header header = new BasicHeader(key, val);
            headerArray[index++] = header;
        }
        return headerArray;
    }

    public static void setRequestConfig(HttpPost httpPost, RequestConfig requestConfig) {
        if (null != requestConfig) {
            httpPost.setConfig(requestConfig);
        }
    }

    public static Map<String, String> objectMap2StringMap(Map<String, Object> dataMap) {
        if (null == dataMap || dataMap.size() <= 0) {
            return null;
        }
        if (dataMap.size() <= 0) {
            return new HashMap<String, String>();
        }
        Map<String, String> resultMap = new HashMap<String, String>();
        for (Map.Entry<String, Object> entry : dataMap.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                resultMap.put(key, null);
            } else {
                resultMap.put(key, value.toString());
            }
        }
        return resultMap;
    }

    public static Map<String, Object> stringMap2ObjectMap(Map<String, String> dataMap) {
        if (null == dataMap || dataMap.size() <= 0) {
            return null;
        }
        if (dataMap.size() <= 0) {
            return new HashMap<String, Object>();
        }
        Map<String, Object> resultMap = new HashMap<String, Object>();
        for (Map.Entry<String, String> entry : dataMap.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            resultMap.put(key, value);
        }
        return resultMap;
    }

    public static CloseableHttpClient getHttpclient() {
        return httpclient;
    }
}

