/**
 * Name: JIAFU GUO
 * Course: CS-665 Software Designs & Patterns
 * Date: 12/08/2026
 * File Name: Courier.java
 * Description: Whoever a delivery request can be assigned to.
 */

package edu.bu.met.cs665.delivery;

/**
 * The delivery package's view of a driver: someone with a name who can take a request.
 * DeliveryDispatcher and DeliveryRequest depend on this small interface, not on the Driver
 * class, so the delivery package does not depend on the participant package.
 * Driver implements it.
 */
public interface Courier {

    /**
     * Human-readable name, used in log and error messages.
     *
     * @return the name of this courier
     */
    String getName();

}