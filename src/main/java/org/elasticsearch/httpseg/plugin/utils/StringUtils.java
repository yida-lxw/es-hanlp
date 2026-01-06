package org.elasticsearch.httpseg.plugin.utils;

public class StringUtils {

    public static boolean isEmpty(String text) {
        return null == text || text.isEmpty();
    }

    public static boolean isNotEmpty(String text) {
        return !isEmpty(text);
    }


    /**
     * 判断字符串是否由纯数字组成
     *
     * @param str
     * @return
     */
    public static boolean isNumeric(String str) {
        boolean flag = true;

        if (null == str || str.length() == 0) {
            flag = false;
        } else {
            for (int i = str.length(); --i >= 0; ) {
                if (!Character.isDigit(str.charAt(i))) {
                    flag = false;
                }
            }
        }
        return flag;
    }

    /**
     * 替换路径中的反斜杠为斜杠
     *
     * @param appRootPath
     */
    public static String replaceBackSlash(String appRootPath, boolean endsWithSlash) {
        if (null != appRootPath && !"".equals(appRootPath)) {
            appRootPath = appRootPath.replace("\\", "/");
        }
        if (endsWithSlash && !appRootPath.endsWith("/")) {
            appRootPath = appRootPath + "/";
        }
        return appRootPath;
    }

    /**
     * 替换路径中的反斜杠为斜杠
     *
     * @param appRootPath
     */
    public static String replaceBackSlash(String appRootPath) {
        return replaceBackSlash(appRootPath, false);
    }
}
