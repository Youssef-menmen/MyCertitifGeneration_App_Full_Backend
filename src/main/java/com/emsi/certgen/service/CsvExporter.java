package com.emsi.certgen.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** CSV compatible Excel : UTF-8 avec BOM, séparateur « ; ». */
public final class CsvExporter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CsvExporter() {}

    public static String date(LocalDateTime d) {
        return d == null ? "" : DATE.format(d) + " UTC";
    }

    private static String cell(Object value) {
        String s = value == null ? "" : String.valueOf(value);
        // Protection contre l'injection de formules dans Excel
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    public static ResponseEntity<byte[]> response(String filename, List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder("﻿");
        sb.append(String.join(";", headers.stream().map(CsvExporter::cell).toList())).append("\r\n");
        for (List<Object> row : rows) {
            sb.append(String.join(";", row.stream().map(CsvExporter::cell).toList())).append("\r\n");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }
}
