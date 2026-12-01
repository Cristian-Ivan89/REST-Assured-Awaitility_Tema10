package com.hapifyme.api.tests;

import com.hapifyme.api.models.*;
import com.hapifyme.api.utils.ApiPoller;
import com.hapifyme.api.utils.ConfigManager;
import com.hapifyme.api.utils.DataGenerator;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;

public class UserLifecycleTest {

    private String firstName;
    private String lastName;
    private String email;
    private String password;

    private String userId;
    private String apiKey;
    private String username;
    private String confirmationToken;
    private String bearerToken;

    @BeforeClass
    public void setup() {
        RestAssured.baseURI = ConfigManager.BASE_URL;
        firstName = DataGenerator.getRandomFirstName();
        lastName = DataGenerator.getRandomLastName();
        email = DataGenerator.getRandomEmail();
        password = DataGenerator.getRandomPassword();
    }

    @Test(priority = 1)
    public void testRegisterUser() {
        RegisterRequest registerRequest = new RegisterRequest(firstName, lastName, email, password);

        Response response = given()
                .log().all()
                .contentType(ContentType.JSON)
                .body(registerRequest)
                .when()
                .post(ConfigManager.REGISTER_ENDPOINT);

        response.then().log().all();
        Assert.assertEquals(response.getStatusCode(), 201, "Statusul la register trebuie sa fie 201");

        RegisterResponse registerResponse = response.as(RegisterResponse.class);
        userId = registerResponse.getUserId();
        apiKey = registerResponse.getApiKey();
        username = registerResponse.getUsername();

        Assert.assertNotNull(userId, "user_id nu trebuie sa fie null");
        Assert.assertNotNull(apiKey, "api_key nu trebuie sa fie null");
        Assert.assertNotNull(username, "username nu trebuie sa fie null");
    }

    @Test(priority = 2, dependsOnMethods = "testRegisterUser")
    public void testRetrieveAndConfirmToken() {
        confirmationToken = ApiPoller.waitForConfirmationToken(apiKey, email);
        Assert.assertNotNull(confirmationToken, "confirmation_token nu a fost generat la timp");

        Response response = given()
                .queryParam("token", confirmationToken)
                .when()
                .get(ConfigManager.CONFIRM_EMAIL_ENDPOINT);

        Assert.assertEquals(response.getStatusCode(), 200, "Confirmarea email-ului a esuat");
    }

    @Test(priority = 3, dependsOnMethods = "testRetrieveAndConfirmToken")
    public void testLoginUser() {
        LoginRequest loginRequest = new LoginRequest(username, password);

        Response response = given()
                .contentType(ContentType.JSON)
                .body(loginRequest)
                .when()
                .post(ConfigManager.LOGIN_ENDPOINT);

        Assert.assertEquals(response.getStatusCode(), 200, "Login-ul a esuat");

        LoginResponse loginResponse = response.as(LoginResponse.class);
        bearerToken = loginResponse.getToken();
        Assert.assertNotNull(bearerToken, "Bearer token nu trebuie sa fie null");
    }

    @Test(priority = 4, dependsOnMethods = "testLoginUser")
    public void testReadAndValidateProfile() {
        Response response = given()
                .header("Authorization", apiKey)
                .queryParam("api_key", apiKey)
                .queryParam("user_id", userId)
                .when()
                .get(ConfigManager.GET_PROFILE_ENDPOINT);

        response.then().log().all();
        Assert.assertEquals(response.getStatusCode(), 200);

        String prefix = "";
        if (response.jsonPath().get("user") != null) {
            prefix = "user.";
        } else if (response.jsonPath().get("data") != null) {
            prefix = "data.";
        }

        Assert.assertEquals(response.jsonPath().getString(prefix + "email"), email);
        Assert.assertEquals(response.jsonPath().getString(prefix + "first_name"), firstName);
        Assert.assertEquals(response.jsonPath().getString(prefix + "last_name"), lastName);
    }

    @Test(priority = 5, dependsOnMethods = "testReadAndValidateProfile")
    public void testUpdateProfile() {
        String updatedFirstName = "Updated" + firstName;
        UpdateProfileRequest updateRequest = new UpdateProfileRequest(userId, updatedFirstName, lastName, email);

        Response response = given()
                .header("Authorization", apiKey)
                .queryParam("api_key", apiKey)
                .contentType(ContentType.JSON)
                .body(updateRequest)
                .when()
                .put(ConfigManager.UPDATE_PROFILE_ENDPOINT);

        response.then().log().all();
        Assert.assertEquals(response.getStatusCode(), 200, "Update-ul profilului a esuat");
        Assert.assertEquals(response.jsonPath().getString("status"), "success", "Update-ul nu a returnat status success");
    }



    @Test(priority = 6, dependsOnMethods = "testUpdateProfile")
    public void testDeleteProfileAndNegativeChecks() {
        Response deleteResponse = given()
                .header("Authorization", "Bearer " + bearerToken)
                .when()
                .delete(ConfigManager.DELETE_PROFILE_ENDPOINT);

        Assert.assertEquals(deleteResponse.getStatusCode(), 200, "Stergerea profilului a esuat");

        Response getAfterDelete = given()
                .header("Authorization", apiKey)
                .queryParam("user_id", userId)
                .when()
                .get(ConfigManager.GET_PROFILE_ENDPOINT);

        Assert.assertEquals(getAfterDelete.getStatusCode(), 200);
        Assert.assertEquals(getAfterDelete.jsonPath().getString("status"), "error");
        Assert.assertEquals(getAfterDelete.jsonPath().getString("message"), "User not found.");

        LoginRequest loginRequest = new LoginRequest(username, password);
        Response loginAfterDelete = given()
                .contentType(ContentType.JSON)
                .body(loginRequest)
                .when()
                .post(ConfigManager.LOGIN_ENDPOINT);

        Assert.assertEquals(loginAfterDelete.getStatusCode(), 401, "Login-ul dupa stergere ar trebui sa intoarca 401");
    }
}
