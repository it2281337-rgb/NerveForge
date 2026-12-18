package dev.sv;

/** Keeps remote player rendering in sync with already time-scaled network updates. */
public interface RemoteMotion {
    void sv$advanceNetworkMotion();
}