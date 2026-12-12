package com.netflow;

record NetworkSummary(int total, int online, int warning, int offline,
                      double avgCpu, double avgMem, double avgLatency, double avgLoss) { }
