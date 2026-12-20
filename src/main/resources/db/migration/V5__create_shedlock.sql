-- Locks of the scheduled tasks that run on one instance at a time (ShedLock): one row per task, taken when
-- lock_until is past, by the instance named in locked_by.
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    lock_until TIMESTAMP(3) NOT NULL,
    locked_at  TIMESTAMP(3) NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);
