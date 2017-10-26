package com.tools.utils.string;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by Administrator on 2016/8/12.
 */
public class PatternUtils {

//    public static final String URL_PATTERN = "(http|https)://([^\\u4E00-\\u9FA5\\s]*)";
    public static final String URL_PATTERN = "(http|https|esport766)://[a-zA-Z0-9/=&?.%+()]+";
    /**
     * 匹配url   以http://和https://开头，以空格和中文字符结尾
     * @param text
     * @return
     */
    public static List<String> patternUrl(String text){
        Pattern pattern = Pattern.compile(URL_PATTERN, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);

        List<String> resultList = null;

        boolean isFind = matcher.find();
        while (isFind){
            if (resultList == null) resultList = new ArrayList<>();

            resultList.add(matcher.group());
            resultList.add(matcher.start() + "");
            resultList.add(matcher.end() + "");

            isFind = matcher.find();
        }

        return resultList;
    }

    public static void patternReplaceUrl(String text, String replacement, StringBuffer stringBuffer, List<Integer> replaceIndex, List<String> linkList){
        Pattern pattern = Pattern.compile(URL_PATTERN, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);

        boolean isFind = matcher.find();
        while (isFind){
            matcher.appendReplacement(stringBuffer, replacement);

            replaceIndex.add(stringBuffer.length() - replacement.length());
            replaceIndex.add(stringBuffer.length());

            linkList.add(matcher.group());

            isFind = matcher.find();
        }

        matcher.appendTail(stringBuffer);
    }

}
