package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class HandwritingRequestGateTest {
    @Test
    public void newestRequestInvalidatesPreviousRequest() {
        HandwritingRequestGate gate = new HandwritingRequestGate();

        int first = gate.begin();
        int second = gate.begin();

        assertFalse(gate.isCurrent(first));
        assertTrue(gate.isCurrent(second));
    }

    @Test
    public void canvasEditInvalidatesPendingRecognition() {
        HandwritingRequestGate gate = new HandwritingRequestGate();

        int request = gate.begin();
        gate.invalidate();

        assertFalse(gate.isCurrent(request));
    }

    @Test
    public void laterRequestBecomesCurrentAfterInvalidation() {
        HandwritingRequestGate gate = new HandwritingRequestGate();

        int oldRequest = gate.begin();
        gate.invalidate();
        int newRequest = gate.begin();

        assertFalse(gate.isCurrent(oldRequest));
        assertTrue(gate.isCurrent(newRequest));
    }
}
