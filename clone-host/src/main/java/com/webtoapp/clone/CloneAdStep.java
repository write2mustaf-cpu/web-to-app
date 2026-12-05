package com.webtoapp.clone;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class CloneAdStep {

    static final String TYPE_OPEN_LINK = "OPEN_LINK";
    static final String TYPE_OPEN_URL = "OPEN_URL";
    static final String TYPE_OPEN_APP = "OPEN_APP";
    static final String TYPE_OPEN_STORE = "OPEN_STORE";
    static final String TYPE_DIAL = "DIAL";
    static final String TYPE_SEND_SMS = "SEND_SMS";
    static final String TYPE_SEND_EMAIL = "SEND_EMAIL";
    static final String TYPE_SHOW_TOAST = "SHOW_TOAST";
    static final String TYPE_COPY_TEXT = "COPY_TEXT";
    static final String TYPE_SHARE = "SHARE";
    static final String TYPE_CLOSE = "CLOSE";
    static final String TYPE_CONTINUE = "CONTINUE";
    static final String TYPE_NEXT_STAGE = "NEXT_STAGE";
    static final String TYPE_SET_VARIABLE = "SET_VARIABLE";
    static final String TYPE_SHOW_LINKS = "SHOW_LINKS";
    static final String TYPE_HIDE_LINKS = "HIDE_LINKS";
    static final String TYPE_VALIDATE_ACTIVATION = "VALIDATE_ACTIVATION";
    static final String TYPE_WAIT = "WAIT";
    static final String TYPE_IF_VARIABLE = "IF_VARIABLE";
    static final String TYPE_ELSE = "ELSE";
    static final String TYPE_END_IF = "END_IF";
    static final String TYPE_STOP = "STOP";
    static final String TYPE_RETURN_RESULT = "RETURN_RESULT";

    static final int MAX_STEPS = 20;
    static final int MAX_RETRIES = 3;

    static final String OP_EQUALS = "EQUALS";
    static final String OP_NOT_EQUALS = "NOT_EQUALS";
    static final String OP_CONTAINS = "CONTAINS";
    static final String OP_GREATER = "GREATER";
    static final String OP_LESS = "LESS";
    static final String OP_IS_EMPTY = "IS_EMPTY";
    static final String OP_IS_NOT_EMPTY = "IS_NOT_EMPTY";

    final String type;
    final String target;
    final String value;
    final long delayMs;
    final int retries;
    final String variable;
    final String conditionOp;
    final String conditionValue;

    CloneAdStep(String type, String target, String value, long delayMs, int retries,
                String variable, String conditionOp, String conditionValue) {
        this.type = type;
        this.target = target;
        this.value = value;
        this.delayMs = Math.max(0L, Math.min(30000L, delayMs));
        this.retries = Math.max(0, Math.min(MAX_RETRIES, retries));
        this.variable = variable;
        this.conditionOp = conditionOp;
        this.conditionValue = conditionValue;
    }

    static List<CloneAdStep> parseList(JSONArray array) {
        List<CloneAdStep> result = new ArrayList<>();
        if (array == null) return result;
        for (int i = 0; i < array.length() && result.size() < MAX_STEPS; i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) continue;
            JSONObject condition = item.optJSONObject("condition");
            result.add(new CloneAdStep(
                    CloneAd.optString(item, "type", TYPE_CLOSE),
                    CloneAd.optString(item, "target", ""),
                    CloneAd.optString(item, "value", ""),
                    item.optLong("delayMs", 0L),
                    item.optInt("retries", 0),
                    condition == null ? "" : CloneAd.optString(condition, "variable", ""),
                    condition == null ? OP_EQUALS : CloneAd.optString(condition, "op", OP_EQUALS),
                    condition == null ? "" : CloneAd.optString(condition, "value", "")
            ));
        }
        return result;
    }

    boolean hasCondition() {
        return !variable.isEmpty();
    }

    boolean evaluate(java.util.Map<String, String> variables) {
        if (!hasCondition()) return true;
        String actual = variables.get(variable);
        if (actual == null) actual = "";
        String expected = conditionValue == null ? "" : conditionValue;
        if (OP_EQUALS.equals(conditionOp)) return actual.equals(expected);
        if (OP_NOT_EQUALS.equals(conditionOp)) return !actual.equals(expected);
        if (OP_CONTAINS.equals(conditionOp)) return actual.contains(expected);
        if (OP_IS_EMPTY.equals(conditionOp)) return actual.isEmpty();
        if (OP_IS_NOT_EMPTY.equals(conditionOp)) return !actual.isEmpty();
        if (OP_GREATER.equals(conditionOp) || OP_LESS.equals(conditionOp)) {
            try {
                double left = Double.parseDouble(actual.trim());
                double right = Double.parseDouble(expected.trim());
                return OP_GREATER.equals(conditionOp) ? left > right : left < right;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }
}
