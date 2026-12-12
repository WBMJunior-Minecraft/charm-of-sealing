package net.wbmjunior.charmofsealing.client.compat;

/** 26.x hands widgets a click as one event. On 1.21.1 it comes as three numbers, gathered here. */
public record MouseButtonEvent(double x, double y, int button) {}
