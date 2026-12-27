package com.rentHub;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class RentHubApplicationTests {

    @Test
    void applicationClassLoads() {
        assertNotNull(RentHubApplication.class);
    }
}
