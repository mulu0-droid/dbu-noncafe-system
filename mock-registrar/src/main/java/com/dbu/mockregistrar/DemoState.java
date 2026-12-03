package com.dbu.mockregistrar;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/** Lets a tester switch on a simulated Registrar outage (to test how the Main Backend reacts). */
@Component
public class DemoState {
    private final AtomicBoolean outage = new AtomicBoolean(false);

    public boolean outage() { return outage.get(); }

    public void setOutage(boolean on) { outage.set(on); }
}
