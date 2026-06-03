# Campus Notifications Microservice Architectural Blueprints

This document details the core architectural specifications, storage layer logic, performance analysis, and reliability strategies for the decentralized campus alert infrastructure.

---

## Stage 1: REST API Layout & Real-Time Transport Topology

### 1. Unified Endpoint Ecosystem
To support complete tracking of student communication channels, the platform exposes the following standard stateless operations:

* **`GET /api/notifications`**
  * *Intent:* Retrieves a chronologically sorted collection of alerts intended for the authenticated student context.
  * *Request Header:* `Authorization: Bearer <token_string>`
  * *Success Response (200 OK):*
    ```json
    {
      "records": [
        {
          "notificationId": "9b1b4e28-347f-4b0d-bf8d-d394b92b95c3",
          "category": "Placement",
          "headline": "Pre-Placement Talk scheduled for Apple Inc. tomorrow at 10 AM.",
          "viewedState": false,
          "timestamp": "2026-06-03T06:45:00Z"
        }
      ],
      "totalRecords": 1
    }

    ## Stage 2

### DB Choice: PostgreSQL
Reason: notifications have structured schema, need relational queries,
support for indexing, and ACID compliance.

### Schema:
Table: notifications
- id UUID PRIMARY KEY
- studentID INT NOT NULL
- type ENUM('Placement', 'Result', 'Event')
- message TEXT
- isRead BOOLEAN DEFAULT false
- createdAt TIMESTAMP DEFAULT NOW()

### Scaling Problems:
- At 50k students × 100 notifications = 5M rows, full table scans get slow
- Solution: Composite index on (studentID, isRead, createdAt DESC)

### Queries:
-- Fetch unread for a student:
SELECT id, type, message, createdAt FROM notifications
WHERE studentID = ? AND isRead = false
ORDER BY createdAt DESC;

## Stage 3

### Is the query accurate?
SELECT * FROM notifications WHERE studentID = 1042 AND isRead = false ORDER BY createdAt DESC;

SELECT * fetches all columns including message/metadata — wasteful.
Should be SELECT id, type, message, createdAt.

### Why is it slow?
No index on (studentID, isRead). Full table scan on 5M rows.

### Fix:
CREATE INDEX idx_notifications_student_unread
ON notifications(studentID, isRead, createdAt DESC);

### Cost before fix: O(n) full scan
### Cost after fix: O(log n) index lookup

### "Index every column" advice — BAD
Indexes slow down INSERT/UPDATE. Only index columns used in WHERE/ORDER BY.

### Query — placement notifications last 7 days:
SELECT id, message, createdAt FROM notifications
WHERE type = 'Placement'
AND createdAt >= NOW() - INTERVAL '7 days';

## Stage 4

Problem: Notifications fetched fresh from DB on every page load.

Solutions:
1. Redis Cache — cache each student's notification list with TTL of 60s.
   Tradeoff: slight staleness vs huge DB relief.

2. Pagination — don't fetch all notifications, fetch 20 at a time.
   Tradeoff: less data per call, but need frontend scroll handling.

3. Read-through cache — on cache miss fetch from DB, store result.
   Invalidate cache when new notification arrives for that student.

Best approach: Redis + Pagination combined.


## Stage 5

### Problem with current pseudocode:
- Sequential loop over 50k students = extremely slow
- If send_email fails at student 25000, remaining 25000 get nothing
- No retry mechanism
- DB insert and email are tightly coupled — if one fails, inconsistent state

### Should DB save and email happen together? NO.
They serve different purposes. DB save should always succeed.
Email is best-effort and can be retried.

### Redesigned approach using Message Queue (e.g. BullMQ / RabbitMQ):

function notify_all(student_ids, message):
    for student_id in student_ids:
        save_to_db(student_id, message)    // always save first
        enqueue_email_job(student_id, message)  // async, retriable
        push_to_app(student_id, message)   // websocket push

Email worker picks up jobs from queue, retries on failure.
Failed jobs go to dead-letter queue for manual review.

### Result: 
- DB is always consistent
- Emails are reliable with retry
- Fast — not blocked by email API latency