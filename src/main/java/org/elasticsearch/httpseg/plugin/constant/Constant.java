package org.elasticsearch.httpseg.plugin.constant;

/**
 * @author yida
 * @package com.hydangan.common.consts
 * @date 2023-11-25 09:18
 * @description 常量类
 */
public class Constant {
    /**
     * 简体字段名称固定后缀
     */
    public static final String SIMPLE_FIELD_NAME_SUFFIX = "_simple";


    public static final String CHARSET_GBK = "GBK";
    public static final String CHARSET_GB2312 = "GB2312";
    public static final String DEFAULT_CHARSET = "UTF-8";
    public static final String DEFAULT_USER_TIMEZONE = "Asia/Shanghai";

    /**
     * Http请求头：Content-Type
     */
    public static final String CONTENT_TYPE_HEADER_KEY = "Content-Type";

    /**
     * 缓冲区大小(单位:byte)
     */
    public static final int DEFAULT_BUFFER_SIZE = 1024 * 1024;

    public static final String DEFAULT_MIME_TYPE_TEXT = "text/plain";

    public static final String DEFAULT_MIME_TYPE_JSON = "application/json";
}
