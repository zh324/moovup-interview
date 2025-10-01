package com.example.ratelimiter;

public class RateLimiterTest {
    public static void main(String[] args) {
        basicFunctionalityTest();
        burstHandlingTest_sameTimestamp();
        burstHandlingTest_smallDeltas();
        timeBasedLeakingTest();
        multipleUsersTest();
        edgeCaseTimestampBackwardsTest();
        largeTimeGapTest();
    }

    static void basicFunctionalityTest() {
        System.out.println("=== basicFunctionalityTest ===");
        RateLimiter limiter = RateLimiter.create(5, 1.0);
        RateLimiter.Result r1 = limiter.allowRequest("user1", 0.0);
        System.out.println("allowed1=" + r1.allowed() + " state=" + r1.limiter().getBucketState("user1"));
        RateLimiter.Result r2 = r1.limiter().allowRequest("user1", 1.0);
        System.out.println("allowed2=" + r2.allowed() + " state=" + r2.limiter().getBucketState("user1"));
    }

    static void burstHandlingTest_sameTimestamp() {
        System.out.println("=== burstHandlingTest_sameTimestamp ===");
        RateLimiter lim = RateLimiter.create(3, 0.5); // capacity 3
        double t = 0.0;
        for (int i = 1; i <= 6; i++) {
            RateLimiter.Result res = lim.allowRequest("burstUser", t);
            System.out.println("req#" + i + " allowed=" + res.allowed() + " bucket=" + res.limiter().getBucketState("burstUser"));
            lim = res.limiter(); // 更新 limiter 引用为返回的新实例
            // rapid requests: same timestamp so no leak
        }
    }

    static void burstHandlingTest_smallDeltas() {
        System.out.println("=== burstHandlingTest_smallDeltas ===");
        RateLimiter lim = RateLimiter.create(3, 0.5); // leak 0.5 units/sec
        double t = 0.0;
        for (int i = 1; i <= 6; i++) {
            RateLimiter.Result res = lim.allowRequest("burstUser", t);
            System.out.println("req#" + i + " t=" + t + " allowed=" + res.allowed() + " bucket=" + res.limiter().getBucketState("burstUser"));
            lim = res.limiter();
            t += 0.5; // 每次间隔 0.5s，会泄漏 0.25 单位
        }
    }

    static void timeBasedLeakingTest() {
        System.out.println("=== timeBasedLeakingTest ===");
        RateLimiter limiter = RateLimiter.create(2, 1.0); // leaks 1 unit/sec
        RateLimiter.Result r1 = limiter.allowRequest("u", 0.0); // level =1
        System.out.println("after t=0 allowed=" + r1.allowed() + " " + r1.limiter().getBucketState("u"));
        RateLimiter.Result r2 = r1.limiter().allowRequest("u", 0.5); // level -> 1 +1 =2 (no leak enough)
        System.out.println("after t=0.5 allowed=" + r2.allowed() + " " + r2.limiter().getBucketState("u"));
        RateLimiter.Result r3 = r2.limiter().allowRequest("u", 2.5); // elapsed 2.0s => leaked 2 => level 0 then +1
        System.out.println("after t=2.5 allowed=" + r3.allowed() + " " + r3.limiter().getBucketState("u"));
    }

    static void multipleUsersTest() {
        System.out.println("=== multipleUsersTest ===");
        RateLimiter limiter = RateLimiter.create(2, 0.5);
        RateLimiter.Result a = limiter.allowRequest("alice", 0.0);
        RateLimiter.Result b = a.limiter().allowRequest("bob", 0.0);
        RateLimiter.Result a2 = b.limiter().allowRequest("alice", 1.0);
        System.out.println("alice state=" + a2.limiter().getBucketState("alice"));
        System.out.println("bob state=" + a2.limiter().getBucketState("bob"));
    }

    static void edgeCaseTimestampBackwardsTest() {
        System.out.println("=== edgeCaseTimestampBackwardsTest ===");
        RateLimiter limiter = RateLimiter.create(2, 1.0);
        RateLimiter.Result r1 = limiter.allowRequest("u", 10.0);
        System.out.println("t=10 allowed=" + r1.allowed() + " " + r1.limiter().getBucketState("u"));
        // go backwards in time
        RateLimiter.Result r2 = r1.limiter().allowRequest("u", 5.0);
        System.out.println("t=5 allowed=" + r2.allowed() + " " + r2.limiter().getBucketState("u"));
    }

    static void largeTimeGapTest() {
        System.out.println("=== largeTimeGapTest ===");
        RateLimiter limiter = RateLimiter.create(5, 2.0); // leaks 2 units/sec
        RateLimiter.Result r1 = limiter.allowRequest("u", 0.0);
        // jump forward 100 seconds -> bucket should be fully leaked
        RateLimiter.Result r2 = r1.limiter().allowRequest("u", 100.0);
        System.out.println("after 100s allowed=" + r2.allowed() + " " + r2.limiter().getBucketState("u"));
    }
}
