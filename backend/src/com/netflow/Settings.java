package com.netflow;

record Settings(int refreshSeconds, boolean notifyOffline, boolean notifyCritical, int minPasswordLen) { }
