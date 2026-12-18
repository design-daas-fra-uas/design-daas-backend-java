package de.frauas.design.backend.shared;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.frauas.design.backend.desktop.dto.DesktopCreateRequest;
import de.frauas.design.backend.permission.dto.EndpointSyncRequest;
import de.frauas.design.backend.shared.dto.ErrorResponse;
import de.frauas.design.backend.user.dto.PatchUserRequest;
import de.frauas.design.backend.user.dto.UserDto;
import de.frauas.design.backend.user.dto.UserGroupDto;
import de.frauas.design.backend.user.dto.ValidateEmailRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The JSON of the DTOs is the contract with the frontend and design-daas: records must not change it. */
class DtoJsonContractTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void userDtoKeepsItsFieldNames() throws Exception {
        String json = mapper.writeValueAsString(new UserDto(1, "n", "e@x.de", "user", List.of(2), true));
        assertThat(mapper.readTree(json).fieldNames()).toIterable()
                .containsExactlyInAnyOrder("id", "name", "email", "role", "groups", "enabled");
    }

    @Test
    void userGroupDtoOmitsNullUserIds() throws Exception {
        String json = mapper.writeValueAsString(new UserGroupDto(1, "g", "d", null));
        assertThat(mapper.readTree(json).has("userIds")).isFalse();
    }

    @Test
    void errorResponseIsJustTheMessage() throws Exception {
        assertThat(mapper.writeValueAsString(new ErrorResponse("boom"))).isEqualTo("{\"message\":\"boom\"}");
    }

    @Test
    void validateEmailReadsRegistrationCodeInSnakeCase() throws Exception {
        ValidateEmailRequest r = mapper.readValue("{\"email\":\"a@b.de\",\"registration_code\":\"123\"}", ValidateEmailRequest.class);
        assertThat(r.registrationCode()).isEqualTo("123");
    }

    @Test
    void partialRequestsAcceptMissingAndUnknownFields() throws Exception {
        PatchUserRequest r = mapper.readerFor(PatchUserRequest.class)
                .without(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .readValue("{\"name\":\"x\",\"other\":1}");
        assertThat(r.name()).isEqualTo("x");
        assertThat(r.email()).isNull();
        assertThat(r.groups()).isNull();
    }

    @Test
    void nestedRequestsAreRead() throws Exception {
        DesktopCreateRequest d = mapper.readValue(
                "{\"description\":\"d\",\"groups\":[{\"description\":\"g\"}]}", DesktopCreateRequest.class);
        assertThat(d.groups()).hasSize(1);
        assertThat(d.groups().get(0).description()).isEqualTo("g");
        EndpointSyncRequest e = mapper.readValue(
                "{\"endpoints\":[{\"functionName\":\"f\",\"description\":\"x\"}]}", EndpointSyncRequest.class);
        assertThat(e.endpoints().get(0).functionName()).isEqualTo("f");
    }
}
