package com.urbanmove.identity.adapters.out;

import static java.util.stream.Collectors.toUnmodifiableSet;

import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.ports.out.UserDirectory;
import java.util.Optional;
import java.util.Set;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminListGroupsForUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.GroupType;

public record CognitoUserDirectory(CognitoIdentityProviderClient cognito, String poolId)
    implements UserDirectory {

  private static final CognitoRejectionTranslator REJECTIONS =
      CognitoRejectionTranslator.ofUsers();

  @Override
  public String emailOf(String userId) {
    AdminGetUserResponse user =
        REJECTIONS.call(
            () -> cognito.adminGetUser(call -> call.userPoolId(poolId).username(userId)));
    return user.userAttributes().stream()
        .filter(attribute -> attribute.name().equals("email"))
        .map(AttributeType::value)
        .findFirst()
        .orElseThrow();
  }

  @Override
  public Set<Role> rolesOf(String userId) {
    AdminListGroupsForUserResponse groups =
        REJECTIONS.call(
            () -> cognito.adminListGroupsForUser(call -> call.userPoolId(poolId).username(userId)));
    return groups.groups().stream()
        .map(GroupType::groupName)
        .map(Role::named)
        .flatMap(Optional::stream)
        .collect(toUnmodifiableSet());
  }

  @Override
  public void addRole(String userId, Role role) {
    REJECTIONS.call(
        () ->
            cognito.adminAddUserToGroup(
                call -> call.userPoolId(poolId).username(userId).groupName(role.group())));
  }

  @Override
  public void removeRole(String userId, Role role) {
    REJECTIONS.call(
        () ->
            cognito.adminRemoveUserFromGroup(
                call -> call.userPoolId(poolId).username(userId).groupName(role.group())));
  }

  @Override
  public void setPassword(String userId, String password) {
    REJECTIONS.call(
        () ->
            cognito.adminSetUserPassword(
                call ->
                    call.userPoolId(poolId).username(userId).password(password).permanent(true)));
  }

  @Override
  public void disable(String userId) {
    REJECTIONS.call(
        () -> cognito.adminDisableUser(call -> call.userPoolId(poolId).username(userId)));
  }

  @Override
  public void closeSessions(String userId) {
    REJECTIONS.call(
        () -> cognito.adminUserGlobalSignOut(call -> call.userPoolId(poolId).username(userId)));
  }
}
