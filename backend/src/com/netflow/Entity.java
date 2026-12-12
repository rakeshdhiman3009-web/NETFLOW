package com.netflow;

/** Anything stored in a database table with a numeric id (0 = not saved yet). */
interface Entity {
    int id();
}
