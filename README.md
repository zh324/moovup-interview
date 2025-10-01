Here are some of my thought processes:

The implementation is an immutable, per-user leaky-bucket rate limiter.
Each RateLimiter instance holds a map of userId → Bucket.
Each Bucket is immutable and contains the leak-state (level, lastTimestamp) plus some audit fields for debugging (lastSeenRequestTimestamp, lastRejectedTimestamp).
allowRequest is a function that returns a Result containing a boolean decision and a new RateLimiter instance representing the updated state.
Also, when we reject the request, we will not update the lastTimestamp that is used for bucket leaking calculation so that we will not be messed up with timestamps that go backwards. The elapsed time is never negative. And that we still accept request with timestamps that goes backwards.


Tradeoffs:

1. Obvisouly each time when we return the immutable result, it requires copying the map per update which increases allocation and possible GC pressure under high QPS
2. We are not updating lastTimestamp on rejection, this preserves leak semantics and makes behavior easier to reason about and reproduce; however, it will require some extra fields for debugging, which are the audit fields that I add
3. Clamping negative elapsed to zero and preventing lastTimestamp from decreasing prevents negative leaks and time-travel exploits, but we also allows clients to submit earlier timestamps that still consume capacity. We need to consider whether we should trust the client-side timestamps or not.
4. The implementation is single threaded, and in actual multithreaded production situation, we will probably need to use ConcurrentHashMap<String,Bucket> buckets and ConcurrentHashMap.compute method to deal with race conditions and make sure the update is atomic. Or we can use database to store these information and use DB for atomic updates. 
