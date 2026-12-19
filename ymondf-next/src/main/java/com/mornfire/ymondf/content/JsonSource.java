package com.mornfire.ymondf.content;

import java.util.Map;

public interface JsonSource {

    Map<String, String> read(String directory);
}
