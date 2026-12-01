package com.hapifyme.api.utils;

import net.datafaker.Faker;

public class DataGenerator {
    private static final Faker faker = new Faker();

    public static String getRandomFirstName() {
        return faker.name().firstName();
    }

    public static String getRandomLastName() {
        return faker.name().lastName();
    }

    public static String getRandomEmail() {
        return "test_user_" + System.currentTimeMillis() + "@gmail.com";
    }

    public static String getRandomPassword() {
        return "Pass" + System.currentTimeMillis() + "!";
    }
}
