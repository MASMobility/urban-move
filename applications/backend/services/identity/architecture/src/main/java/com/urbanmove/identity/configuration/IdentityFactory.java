package com.urbanmove.identity.configuration;

import com.urbanmove.identity.adapters.out.CognitoAccountRegistry;
import com.urbanmove.identity.adapters.out.CognitoMfaEnroller;
import com.urbanmove.identity.adapters.out.CognitoSessionProvider;
import com.urbanmove.identity.adapters.out.CognitoUserDirectory;
import com.urbanmove.identity.adapters.out.EventBridgeRegistrationAnnouncer;
import com.urbanmove.identity.application.DirectoryAccountCloser;
import com.urbanmove.identity.application.DirectoryPasswordChanger;
import com.urbanmove.identity.application.DirectoryRegistrationCompleter;
import com.urbanmove.identity.application.DirectoryRoleAssigner;
import com.urbanmove.identity.domain.rules.FirstRoleRule;
import com.urbanmove.identity.ports.in.AccountCloser;
import com.urbanmove.identity.ports.in.PasswordChanger;
import com.urbanmove.identity.ports.in.RegistrationCompleter;
import com.urbanmove.identity.ports.in.RoleAssigner;
import com.urbanmove.identity.ports.out.AccountRegistry;
import com.urbanmove.identity.ports.out.MfaEnroller;
import com.urbanmove.identity.ports.out.RegistrationAnnouncer;
import com.urbanmove.identity.ports.out.SessionProvider;
import com.urbanmove.identity.ports.out.UserDirectory;
import com.urbanmove.shared.adapters.out.LambdaActivityLog;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import com.urbanmove.shared.ports.out.ActivityLog;
import java.time.Clock;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;

public record IdentityFactory(
    CognitoIdentityProviderClient cognito, LambdaConfiguration configuration) {

  public static IdentityFactory fromEnvironment() {
    CognitoIdentityProviderClient cognito =
        AwsClientFactory.create(CognitoIdentityProviderClient.builder());
    return new IdentityFactory(cognito, LambdaConfiguration.fromEnvironment());
  }

  public AccountRegistry accounts() {
    return new CognitoAccountRegistry(cognito, configuration.required("SIGN_UP_CLIENT_ID"));
  }

  public SessionProvider sessions() {
    return new CognitoSessionProvider(cognito, poolId(), clientId());
  }

  public MfaEnroller mfa() {
    return new CognitoMfaEnroller(cognito, poolId(), clientId());
  }

  public UserDirectory users() {
    return new CognitoUserDirectory(cognito, poolId());
  }

  public RoleAssigner roleAssigner() {
    return new DirectoryRoleAssigner(users());
  }

  public PasswordChanger passwordChanger() {
    return new DirectoryPasswordChanger(users(), sessions());
  }

  public RegistrationCompleter registrationCompleter() {
    return new DirectoryRegistrationCompleter(users(), announcer(), firstRole(), Clock.systemUTC());
  }

  public AccountCloser accountCloser() {
    return new DirectoryAccountCloser(users());
  }

  public ActivityLog log() {
    return new LambdaActivityLog();
  }

  private RegistrationAnnouncer announcer() {
    EventBridgeClient bridge = AwsClientFactory.create(EventBridgeClient.builder());
    return new EventBridgeRegistrationAnnouncer(bridge, configuration.required("EVENT_BUS_NAME"));
  }

  private FirstRoleRule firstRole() {
    return new FirstRoleRule(configuration.optional("ADMIN_EMAIL"));
  }

  private String poolId() {
    return configuration.required("USER_POOL_ID");
  }

  private String clientId() {
    return configuration.required("USER_POOL_CLIENT_ID");
  }
}
