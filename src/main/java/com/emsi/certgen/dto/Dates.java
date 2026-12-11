package com.emsi.certgen.dto;

/** Format JSON commun : dates UTC ISO-8601 avec suffixe Z (lisible par new Date() côté navigateur). */
public final class Dates {
    public static final String JSON_PATTERN = "yyyy-MM-dd'T'HH:mm:ss'Z'";

    private Dates() {}
}
