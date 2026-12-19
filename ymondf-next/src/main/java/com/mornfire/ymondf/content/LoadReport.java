package com.mornfire.ymondf.content;

import java.util.ArrayList;
import java.util.List;

public final class LoadReport {
    private final List<String> errors = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    public void error(String message) {
        errors.add(message);
    }

    public void warn(String message) {
        warnings.add(message);
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public List<String> warnings() {
        return List.copyOf(warnings);
    }

    public boolean clean() {
        return errors.isEmpty() && warnings.isEmpty();
    }

    public String summary() {
        return "错误 " + errors.size() + " 条，警告 " + warnings.size() + " 条";
    }
}
