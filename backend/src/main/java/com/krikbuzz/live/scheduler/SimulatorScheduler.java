package com.krikbuzz.live.scheduler;

import com.krikbuzz.live.simulator.CricketSimulatorService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SimulatorScheduler {
    private final CricketSimulatorService simulatorService;
    public SimulatorScheduler(CricketSimulatorService simulatorService) { this.simulatorService = simulatorService; }

    @Scheduled(fixedDelayString = "${krikbuzz.simulator.interval-ms:3000}", initialDelayString = "1500")
    public void runSimulatorTick() { simulatorService.tickDefaultMatch(); }
}
