package com.iot.ingestion;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/benchmark")
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    public BenchmarkController(BenchmarkService benchmarkService) {
        this.benchmarkService = benchmarkService;
    }

    @GetMapping("/run")
    public String run() {
        benchmarkService.runBenchmark();
        return "OK";
    }

    @GetMapping("/start-realtime")
    public String start() {
        benchmarkService.startRealTimeGeneration();
        return "Started";
    }

    @GetMapping("/stop-realtime")
    public String stop() {
        benchmarkService.stopRealTimeGeneration();
        return "Stopped";
    }
}