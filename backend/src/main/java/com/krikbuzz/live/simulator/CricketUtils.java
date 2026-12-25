package com.krikbuzz.live.simulator;

public final class CricketUtils {
    private CricketUtils() {}

    public static String formatOvers(int legalBalls) {
        if (legalBalls < 0) return "0.0";
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double currentRunRate(int runs, int legalBalls) {
        if (legalBalls <= 0) return 0.0;
        return roundTwoDecimals((runs * 6.0) / legalBalls);
    }

    public static Double requiredRunRate(Integer target, int currentRuns, int legalBalls, int oversPerInnings) {
        if (target == null) return null;
        int runsNeeded = Math.max(0, target - currentRuns);
        int ballsRemaining = Math.max(0, (oversPerInnings * 6) - legalBalls);
        if (runsNeeded == 0) return 0.0;
        if (ballsRemaining == 0) return null;
        return roundTwoDecimals((runsNeeded * 6.0) / ballsRemaining);
    }

    public static double strikeRate(int runs, int ballsFaced) {
        if (ballsFaced <= 0) return 0.0;
        return roundTwoDecimals((runs * 100.0) / ballsFaced);
    }

    public static double economy(int runsConceded, int legalBalls) {
        if (legalBalls <= 0) return 0.0;
        return roundTwoDecimals((runsConceded * 6.0) / legalBalls);
    }

    public static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static String bucketForRuns(int runs) {
        if (runs <= 5) return "0-5";
        if (runs <= 10) return "6-10";
        return "11+";
    }

    public static int bucketIndex(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> throw new IllegalArgumentException("Invalid prediction bucket: " + bucket);
        };
    }

    public static int scorePrediction(String predictedBucket, int actualRuns) {
        int diff = Math.abs(bucketIndex(predictedBucket) - bucketIndex(bucketForRuns(actualRuns)));
        return diff == 0 ? 10 : (diff == 1 ? 3 : 0);
    }
}
