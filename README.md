
| CS-665       | Software Design & Patterns |
|--------------|----------------------------|
| Name         | Jiafu Guo                  |
| Date         | 12/08/2026                 |
| Course       | Fall 2026                  |
| Assignment # | 6                          |

# Assignment Overview

This assignment refactors my Assignment 2, the delivery notification system built with the
Observer pattern: a shop receives an order, a delivery request is broadcast to the drivers,
and a driver can accept, abandon or complete it.

Original code: https://github.com/guojiafu-jeff/cs-665-assignment-2

I found four areas for improvement and changed them in four small steps, running the tests
after each step. The git history of this repository starts with the Assignment 2 commits.

# GitHub Repository Link:
https://github.com/guojiafu-jeff/cs-665-assignment-6

# Summary

| # | Where | Code smell (Task 1) | Change (Task 2) |
|---|---|---|---|
| 1 | `Subscriber` | Interface with methods its clients do not need (Interface Segregation) | Extract Interface: `Subscriber` keeps `update()`, new `Courier` |
| 2 | `DeliveryDispatcher`, `DeliveryRequest` | Feature Envy, Data Class | Move Method: the request owns its state changes, setters removed |
| 3 | `Driver` | One flag with two meanings, which hid a bug | Split into `onDuty` and `busy` |
| 4 | `Driver`, `Shop` | SpotBugs finding `CT_CONSTRUCTOR_THROW` failed the build | Both classes are now `final` |

# 1. `Subscriber` had methods that are not about receiving events

## Opportunity and reasoning

`Subscriber<T>` is the observer role of the Observer pattern, but in Assignment 2 it also
carried two driver concepts:

```java
// Assignment 2, notification/Subscriber.java
public interface Subscriber<T> {
    void update(T event);
    boolean isAvailable();
    String getName();
}
```

- Anything that wants to subscribe is forced to implement availability and a name, even if
  it has neither. This breaks the Interface Segregation Principle.
- The dispatcher used `Subscriber<DeliveryRequest>` as its type for "a driver"
  (`accept(Subscriber<DeliveryRequest> driver, ...)`), so the observer role and the domain
  role were mixed in one type.

## Change

Extract Interface. `Subscriber` keeps only `update()`. A new small interface `Courier` in the
`delivery` package stands for whoever a request can be assigned to. `Driver` implements both.
The availability check moved from the dispatcher's loop into `Driver.update()`: the publisher
notifies every subscriber, and each subscriber decides what to do with the event.

```java
// notification/Subscriber.java
public interface Subscriber<T> {
    void update(T event);
}

// delivery/Courier.java
public interface Courier {
    String getName();
}

// participant/Driver.java
public final class Driver implements Subscriber<DeliveryRequest>, Courier {
    @Override
    public void update(DeliveryRequest request) {
        if (isAvailable()) {
            receivedRequests.add(request);
        }
    }
}
```

`Courier` lives in the `delivery` package on purpose: `participant` already depends on
`delivery`, so `delivery` must not depend back on the `Driver` class.

The new test `testSubscriberNeedsOnlyUpdate` shows the gain. A subscriber that is not a
driver is now one line, which did not compile before:

```java
dispatcher.subscribe(event -> auditLog.add(event));
```

# 2. The dispatcher made the request's decisions

## Opportunity and reasoning

```java
// Assignment 2, delivery/DeliveryDispatcher.java, accept()
if (request.getStatus() != RequestStatus.OPEN) {
    LOGGER.info(driver.getName() + " could not accept " + request);
    return false;
}
request.setStatus(RequestStatus.ASSIGNED);
request.setAssignedDriver(driver);
```

- Feature Envy: `accept()`, `abandon()` and `complete()` read the request's data, decide,
  and write it back. The rules of a request's life cycle were outside the request.
- Data Class: `DeliveryRequest` had only getters and setters, no behavior.
- The status and the assigned driver must change together, but they had two separate
  setters, so nothing in the request guaranteed it.

## Change

Move Method. `DeliveryRequest` now has three checked state changes, `assignTo()`,
`reopenBy()` and `completeBy()`, plus the query `isOpen()`. The two setters and the
dispatcher's private `requireAssignedTo()` were removed.

```java
// delivery/DeliveryRequest.java
boolean assignTo(Courier driver) {
    if (!isOpen()) {
        return false;
    }
    status = RequestStatus.ASSIGNED;
    assignedDriver = driver;
    return true;
}

// delivery/DeliveryDispatcher.java, accept()
if (!request.assignTo(driver)) {
    LOGGER.info(driver.getName() + " could not accept " + request);
    return false;
}
```

`DeliveryDispatcher` no longer mentions `RequestStatus` at all. A new state or a new rule is
now a change in one class.

# 3. One flag in `Driver` meant two things

## Opportunity and reasoning

```java
// Assignment 2, participant/Driver.java
private boolean available;

public void setAvailable(boolean available) {   // on duty / off duty
    this.available = available;
}

public void complete(DeliveryRequest request) { // busy / free
    dispatcher.complete(this, request);
    available = true;
}
```

`available` stored both "on duty" and "not busy with a request". The two facts overwrote each
other: a driver who went off duty during a delivery was put back on duty by `complete()`.

## Change

The flag is split into two fields, each changed in one place only:

```java
// participant/Driver.java
private boolean onDuty;   // changed only by setAvailable()
private boolean busy;     // true from accept() until complete() or abandon()

public boolean isAvailable() {
    return onDuty && !busy;
}
```

This step is different from the others: it changes behavior in that one edge case, so it is
a bug fix that the refactoring revealed. The new test
`testOffDutyDriverStaysOffDutyAfterCompleting` fails on the Assignment 2 logic and passes now.

# 4. `Driver` and `Shop` could be subclassed although their constructors throw

## Opportunity and reasoning

`mvn compile spotbugs:check` failed on Assignment 2 with two findings of
`CT_CONSTRUCTOR_THROW`. Both constructors validate their arguments and throw
`IllegalArgumentException`. If such a class can be subclassed, a subclass can get hold of a
half-built object. Neither class is designed for inheritance.

## Change

```java
// participant/Driver.java
public final class Driver implements Subscriber<DeliveryRequest>, Courier {

// participant/Shop.java
public final class Shop {
```

# Result

The seven Assignment 2 tests were not changed and all pass, which is my evidence that the
behavior is preserved. Two tests were added.

| Check | Assignment 2 | Assignment 6 |
|---|---|---|
| `mvn clean test` | 7 tests pass | 9 tests pass |
| `mvn compile spotbugs:check` | BUILD FAILURE, 2 findings | BUILD SUCCESS, 0 findings |

One change I considered and did not make: replacing the `RequestStatus` enum with the State
pattern. With three states and three transitions it would add four classes for no simpler
code, so the rules stay in `DeliveryRequest`.

# Design pattern

**Observer.** `Publisher<T>` and `Subscriber<T>` are the two roles, `DeliveryDispatcher` is
the publisher, `Driver` is the subscriber and `DeliveryRequest` is the pushed event. The
refactoring made the pattern cleaner: the observer interface is now only `update()`.

# UML Class Diagram

![UML class diagram](uml/UML.jpg)

The same diagram as a PDF: [uml/UML.pdf](uml/UML.pdf).

# How to compile and run

```bash
mvn clean compile
```

```bash
mvn clean test
```

```bash
mvn compile exec:java
```

# Use of AI assistance
I used AI to help me format this README file and write PUML code.