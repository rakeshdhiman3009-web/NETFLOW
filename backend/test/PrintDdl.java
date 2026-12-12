/** Developer check (not part of the program): prints the CREATE TABLE statements so they can be tested with a real SQLite engine. */
package com.netflow;

public class PrintDdl {
    public static void main(String[] args) {
        for (String s : Database.ddl(true)) System.out.println(s);
    }
}
