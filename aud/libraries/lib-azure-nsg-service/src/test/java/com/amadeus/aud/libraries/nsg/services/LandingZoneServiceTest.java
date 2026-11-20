package com.amadeus.aud.libraries.nsg.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.amadeus.aud.libraries.aud.AudService;
import com.amadeus.aud.libraries.common.Constants;
import com.amadeus.aud.libraries.engine.data.configs.AudApiConfig;
import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.producers.VersionCacheKeyGenerator;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.ComponentsRepository;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.DependencyInstancesRepository;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.LandingZonesRepository;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.SubnetInstancesRepository;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.ZoneInstancesRepository;
import com.amadeus.aud.libraries.models.core.db.LandingZone;
import com.amadeus.aud.libraries.models.core.db.Target;
import com.amadeus.aud.libraries.models.core.utils.IPv4Utils;
import com.amadeus.aud.libraries.models.core.utils.PortUtils;
import com.amadeus.aud.libraries.nsg.models.InvalidLandingZone;
import com.amadeus.aud.libraries.nsg.models.LandingZoneNotFound;
import com.amadeus.aud.libraries.nsg.models.NetworkRule;
import com.amadeus.aud.libraries.nsg.models.NetworkSecurity;
import com.amadeus.aud.libraries.nsg.models.SecurityGroupMap;
import com.google.common.collect.TreeRangeSet;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.quarkus.cache.CacheResult;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.ServiceUnavailableException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.invocation.InvocationOnMock;

class LandingZoneServiceTest {

  private NsgService nsgService;
  private AudApiConfig audApiConfig;
  private AudService audService;
  private LandingZoneService service;

  @BeforeEach
  void setUp() {
    nsgService = mock(NsgService.class);
    audApiConfig = mock(AudApiConfig.class);
    audService = mock(AudService.class);
    service =
        new LandingZoneService(
            nsgService, audApiConfig, audService, OpenTelemetry.noop().getTracer("test"));
  }

  @Test
  void getNetworkSecurity_throwsLandingZoneNotFound_whenLandingZoneIsNull() {
    Version version = mock(Version.class);
    doReturn("1.0.0").when(version).getVersionNumber();

    LandingZonesRepository landingZonesRepository = mock(LandingZonesRepository.class);
    doReturn(true).when(landingZonesRepository).isReady();
    doReturn(null).when(landingZonesRepository).get("unknown-lz");
    doReturn(landingZonesRepository).when(version).getLandingZonesRepository();

    assertThatThrownBy(() -> service.getNetworkSecurity(version, "unknown-lz"))
        .isInstanceOf(LandingZoneNotFound.class)
        .hasMessageContaining("unknown-lz");
  }

  @Test
  void getNetworkSecurity_throwsInvalidLandingZone_whenProviderIsNotAzure() {
    Version version = mock(Version.class);
    doReturn("1.0.0").when(version).getVersionNumber();

    LandingZonesRepository landingZonesRepository = mock(LandingZonesRepository.class);
    doReturn(true).when(landingZonesRepository).isReady();
    doReturn(landingZonesRepository).when(version).getLandingZonesRepository();

    LandingZone landingZone = mock(LandingZone.class);
    doReturn(landingZone).when(landingZonesRepository).get("aws-lz");

    Target target = mock(Target.class);
    doReturn("AWS").when(target).getProviderName();
    doReturn(target).when(landingZone).getTarget();

    assertThatThrownBy(() -> service.getNetworkSecurity(version, "aws-lz"))
        .isInstanceOf(InvalidLandingZone.class)
        .hasMessageContaining("not in Azure");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void getNetworkSecurityOnlyOptimizesRulesWhenDebugIsDisabled(boolean debug) {
    Version version = readyVersionForNsg("1.0.0");
    LandingZone landingZone = mock(LandingZone.class);
    Target target = mock(Target.class);
    doReturn(Constants.MICROSOFT_AZURE_PROVIDER).when(target).getProviderName();
    doReturn(target).when(landingZone).getTarget();
    doReturn("lz-1").when(landingZone).getName();
    doReturn(Map.of("environment", "test")).when(landingZone).getTagsAsMap();
    LandingZonesRepository landingZonesRepository = version.getLandingZonesRepository();
    ZoneInstancesRepository zoneInstancesRepository = version.getZoneInstancesRepository();
    doReturn(true).when(landingZonesRepository).isReady();
    doReturn(landingZone).when(landingZonesRepository).get("lz-1");
    doReturn(Uni.createFrom().item(version)).when(audService).getVersion("latest");
    doReturn("api-v1").when(audApiConfig).version();
    doAnswer(
            (InvocationOnMock invocation) -> {
              Map<String, SecurityGroupMap> nsgMap = invocation.getArgument(3);
              boolean debugRules = invocation.getArgument(4);
              SecurityGroupMap securityGroupMap = new SecurityGroupMap();
              securityGroupMap.addInbound(
                  networkRule("First Rule", "80", "Office connectivity", debugRules));
              securityGroupMap.addInbound(
                  networkRule("Second Rule", "443", "Technical access", debugRules));
              nsgMap.put("zone", securityGroupMap);
              nsgMap.put("empty-zone", new SecurityGroupMap());
              SecurityGroupMap singleRuleGroup = new SecurityGroupMap();
              singleRuleGroup.addInbound(
                  networkRule("Single Rule", "22", "Single rule connectivity", debugRules));
              nsgMap.put("single-rule-zone", singleRuleGroup);
              return null;
            })
        .when(nsgService)
        .addBasicConnectivity(eq(version), eq(landingZone), anySet(), anyMap(), eq(debug));
    doAnswer(
            (InvocationOnMock invocation) -> {
              Map<String, SecurityGroupMap> nsgMap = invocation.getArgument(2);
              for (NetworkRule rule : nsgMap.get("zone").getInbound()) {
                rule.setDstCidrs(List.of("10.0.0.0/8"));
              }
              return null;
            })
        .when(nsgService)
        .optimizeDestinationCidr(eq(zoneInstancesRepository), eq(landingZone), anyMap());

    NetworkSecurity result =
        service.getNetworkSecurity("latest", "lz-1", debug).await().indefinitely();

    assertThat(result.getVersion()).isEqualTo("1.0.0");
    assertThat(result.getApiVersion()).isEqualTo("api-v1");
    assertThat(result.getNetworks()).containsOnlyKeys("landing_zone");
    assertThat(result.getSubnets()).isEmpty();
    assertThat(result.getNsgs().tags()).containsEntry("environment", "test");
    assertThat(result.getNsgs().rules()).containsOnlyKeys("zone", "empty-zone", "single-rule-zone");
    assertThat(result.getNsgs().rules().get("single-rule-zone").getInbound())
        .singleElement()
        .extracting(NetworkRule::getComment)
        .isEqualTo(debug ? "Single rule connectivity" : null);
    if (debug) {
      assertThat(result.getNsgs().rules().get("zone").getInbound())
          .hasSize(2)
          .extracting(NetworkRule::getName)
          .containsExactlyInAnyOrder("first_rule", "second_rule");
      assertThat(result.getNsgs().rules().get("zone").getInbound())
          .extracting(NetworkRule::getComment)
          .containsExactlyInAnyOrder("Office connectivity", "Technical access");
      assertThat(result.getNsgs().rules().get("zone").getInbound())
          .allSatisfy(rule -> assertThat(rule.getDstCidrs()).containsExactly("10.1.0.0/24"));
      verify(nsgService, never())
          .optimizeDestinationCidr(eq(zoneInstancesRepository), eq(landingZone), anyMap());
    } else {
      assertThat(result.getNsgs().rules().get("zone").getInbound())
          .singleElement()
          .satisfies((NetworkRule rule) -> {
            assertThat(rule.getPorts()).containsExactly("80", "443");
            assertThat(rule.getDstCidrs()).containsExactly("10.0.0.0/8");
            assertThat(rule.getComment()).isNull();
          });
      verify(nsgService)
          .optimizeDestinationCidr(eq(zoneInstancesRepository), eq(landingZone), anyMap());
    }
  }

  @Test
  void buildNetworkSecurityCacheKeySeparatesDebugAndNormalResults() throws NoSuchMethodException {
    Method method =
        LandingZoneService.class.getMethod(
            "buildNetworkSecurity", Version.class, LandingZone.class, Target.class, boolean.class);
    Version version = mock(Version.class);
    doReturn("1.0.0").when(version).getVersionNumber();
    LandingZone landingZone = mock(LandingZone.class);
    Target target = mock(Target.class);
    VersionCacheKeyGenerator keyGenerator = new VersionCacheKeyGenerator();

    Object normalKey = keyGenerator.generate(method, version, landingZone, target, false);
    Object debugKey = keyGenerator.generate(method, version, landingZone, target, true);

    assertThat(method.getAnnotation(CacheResult.class).cacheName()).isEqualTo("getNetworkSecurity");
    assertThat(debugKey).isNotEqualTo(normalKey);
  }

  private static NetworkRule networkRule(String name, String port, String comment, boolean debug) {
    NetworkRule rule =
        new NetworkRule(
            name,
            TreeRangeSet.create(IPv4Utils.ALL_RANGE_SET),
            TreeRangeSet.create(List.of(IPv4Utils.toRange("10.1.0.0/24"))),
            PortUtils.toRangeSet(List.of(port)),
            "Tcp");
    if (debug) {
      rule.setComment(comment);
    }
    return rule;
  }

  @Test
  void buildNetworkSecurityRecordsSuccessfulSpan() {
    InMemorySpanExporter spanExporter = InMemorySpanExporter.create();
    LandingZoneService tracedService =
        new LandingZoneService(
            nsgService, audApiConfig, audService, tracerExportingTo(spanExporter));
    Version version = readyVersionForNsg("1.0.0");
    LandingZone landingZone = mock(LandingZone.class);
    doReturn("lz-1").when(landingZone).getName();
    Target target = mock(Target.class);

    tracedService.buildNetworkSecurity(version, landingZone, target);

    assertThat(spanExporter.getFinishedSpanItems())
        .singleElement()
        .satisfies((SpanData span) -> {
          assertThat(span.getName()).isEqualTo("nsg.build-network-security");
          assertThat(span.getAttributes().get(AttributeKey.stringKey("aud.version")))
              .isEqualTo("1.0.0");
          assertThat(span.getAttributes().get(AttributeKey.stringKey("aud.landing_zone")))
              .isEqualTo("lz-1");
          assertThat(span.getStatus().getStatusCode()).isNotEqualTo(StatusCode.ERROR);
        });
  }

  @Test
  void buildNetworkSecurityRecordsErrorStatusAndExceptionOnFailure() {
    InMemorySpanExporter spanExporter = InMemorySpanExporter.create();
    LandingZoneService tracedService =
        new LandingZoneService(
            nsgService, audApiConfig, audService, tracerExportingTo(spanExporter));
    Version version = mock(Version.class);
    doReturn("1.0.0").when(version).getVersionNumber();
    doReturn(null).when(version).getDependencyInstancesRepository();
    LandingZone landingZone = mock(LandingZone.class);
    doReturn("lz-1").when(landingZone).getName();
    Target target = mock(Target.class);

    assertThatThrownBy(() -> tracedService.buildNetworkSecurity(version, landingZone, target))
        .isInstanceOf(ServiceUnavailableException.class);

    assertThat(spanExporter.getFinishedSpanItems())
        .singleElement()
        .satisfies((SpanData span) -> {
          assertThat(span.getName()).isEqualTo("nsg.build-network-security");
          assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
          assertThat(span.getEvents())
              .anySatisfy(event -> assertThat(event.getName()).isEqualTo("exception"));
        });
  }

  private static Tracer tracerExportingTo(InMemorySpanExporter spanExporter) {
    return OpenTelemetrySdk.builder()
        .setTracerProvider(
            SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
                .build())
        .build()
        .getTracer(LandingZoneServiceTest.class.getName());
  }

  private static Version readyVersionForNsg(String versionNumber) {
    Version version = mock(Version.class);
    doReturn(versionNumber).when(version).getVersionNumber();
    DependencyInstancesRepository dependencyInstancesRepository =
        mock(DependencyInstancesRepository.class);
    doReturn(true).when(dependencyInstancesRepository).isReady();
    doReturn(dependencyInstancesRepository).when(version).getDependencyInstancesRepository();
    ZoneInstancesRepository zoneInstancesRepository = mock(ZoneInstancesRepository.class);
    doReturn(true).when(zoneInstancesRepository).isReady();
    doReturn(zoneInstancesRepository).when(version).getZoneInstancesRepository();
    SubnetInstancesRepository subnetInstancesRepository = mock(SubnetInstancesRepository.class);
    doReturn(true).when(subnetInstancesRepository).isReady();
    doReturn(subnetInstancesRepository).when(version).getSubnetInstancesRepository();
    ComponentsRepository componentsRepository = mock(ComponentsRepository.class);
    doReturn(true).when(componentsRepository).isReady();
    doReturn(componentsRepository).when(version).getComponentsRepository();
    doReturn(mock(LandingZonesRepository.class)).when(version).getLandingZonesRepository();
    return version;
  }
}
