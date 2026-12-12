package com.netflow;

/** Interface: anything that can be written as one CSV line. Has an abstract, a default and a static method. */
interface Exportable {
    String toCsvRow();                                   // abstract: implementers must provide it

    default String csvLine() { return toCsvRow() + "\n"; }   // default: shared behaviour

    /** Quotes a value for CSV and neutralises spreadsheet formula injection (=, +, -, @). */
    static String escape(String v) {
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+(\\.\\d+)?")) v = "'" + v;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) return "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }
}
