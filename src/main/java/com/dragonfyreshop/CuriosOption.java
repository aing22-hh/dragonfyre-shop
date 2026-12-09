package com.dragonfyreshop;

import java.util.List;

public record CuriosOption(String slotId, List<UpgradeStat> stats) {
    public CuriosOption {
        stats = List.copyOf(stats);
    }
}