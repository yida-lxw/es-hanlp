package org.elasticsearch.httpseg.plugin.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class PropertiesUtils {
    private static final Logger logger = LoggerFactory.getLogger(PropertiesUtils.class);

    /**
     * 加载配置文件并转换为Map
     * @param relativePath 配置文件相对于src/main/resources的相对路径
     * @return 包含配置键值对的Map，如果加载失败返回空Map
     */
    public static Map<String, String> loadProperties(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            return Collections.emptyMap();
        }

        // 确保路径不以斜杠开头
        String path = relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;

        Properties properties = new Properties();
        InputStream inputStream = null;

        try {
            try {
                inputStream = new FileInputStream(relativePath);
            } catch (Exception e) {}
            if(null == inputStream) {
                //尝试从类路径加载（支持JAR包内部）
                inputStream = PropertiesUtils.class.getClassLoader().getResourceAsStream(path);

                // 尝试使用资源URL方式
                if (inputStream == null) {
                    URL resourceUrl = PropertiesUtils.class.getClassLoader().getResource(path);
                    if (resourceUrl != null) {
                        inputStream = resourceUrl.openStream();
                    }
                }
            }

            if (inputStream == null) {
                logger.error("配置文件[{}]未找到", path);
                return Collections.emptyMap();
            }

            // 加载properties文件
            properties.load(inputStream);

            // 转换为Map
            Map<String, String> resultMap = new HashMap<>();
            for (String key : properties.stringPropertyNames()) {
                resultMap.put(key, properties.getProperty(key));
            }
            return resultMap;

        } catch (IOException e) {
            logger.error("加载配置文件[{}]失败: \n{}", path, e.getMessage());
            return Collections.emptyMap();
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException e) {
                    logger.error("关闭文件流失败: \n{}", e.getMessage());
                }
            }
        }
    }

    /**
     * 加载配置文件并获取指定key的值
     * @param relativePath 配置文件相对于src/main/resources的相对路径
     * @param key 配置项的key
     * @return 配置值，如果不存在返回null
     */
    public static String getProperty(String relativePath, String key) {
        Map<String, String> properties = loadProperties(relativePath);
        return properties.get(key);
    }

    /**
     * 加载配置文件并获取指定key的值，支持默认值
     * @param relativePath 配置文件相对于src/main/resources的相对路径
     * @param key 配置项的key
     * @param defaultValue 默认值
     * @return 配置值，如果不存在返回默认值
     */
    public static String getProperty(String relativePath, String key, String defaultValue) {
        Map<String, String> properties = loadProperties(relativePath);
        return properties.getOrDefault(key, defaultValue);
    }
}
