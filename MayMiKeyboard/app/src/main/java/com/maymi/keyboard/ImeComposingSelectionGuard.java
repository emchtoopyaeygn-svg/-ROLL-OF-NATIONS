package com.maymi.keyboard;

/** Prevents delayed IME selection callbacks from clearing an active composing span. */
final class ImeComposingSelectionGuard {
    private ImeComposingSelectionGuard() {}
    static boolean isOutsideActiveSpan(int selection, int composingStart, int composingEnd) {
        return (composingStart == -1 && composingEnd == -1)
                || selection < composingStart || selection > composingEnd;
    }
}
