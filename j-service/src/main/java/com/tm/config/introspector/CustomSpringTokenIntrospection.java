package com.tm.config.introspector;

import com.tm.dto.TokenInfoDto;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2TokenIntrospectionClaimAccessor;
import org.springframework.security.oauth2.core.OAuth2TokenIntrospectionClaimNames;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionAuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.util.Assert;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import java.io.Serial;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
public class CustomSpringTokenIntrospection implements OpaqueTokenIntrospector {

    private static final String AUTHORITY_PREFIX = "SCOPE_";

    private static final ParameterizedTypeReference<Map<String, Object>> STRING_OBJECT_MAP = new ParameterizedTypeReference<>() {
    };

    private final Log logger = LogFactory.getLog(getClass());

    private final RestOperations restOperations;

    private Converter<String, RequestEntity<?>> requestEntityConverter;

    private Converter<OAuth2TokenIntrospectionClaimAccessor, ? extends OAuth2AuthenticatedPrincipal> authenticationConverter = this::defaultAuthenticationConverter;

    public CustomSpringTokenIntrospection(String introspectionUri, RestOperations restOperations) {
        Assert.notNull(introspectionUri, "introspectionUri cannot be null");
        Assert.notNull(restOperations, "restOperations cannot be null");
        this.requestEntityConverter = this.defaultRequestEntityConverter(URI.create(introspectionUri));
        this.restOperations = restOperations;
    }

    private Converter<String, RequestEntity<?>> defaultRequestEntityConverter(URI introspectionUri) {
        return (token) -> {
            HttpHeaders headers = requestHeaders();
            MultiValueMap<String, String> body = requestBody(token);
            return new RequestEntity<>(body, headers, HttpMethod.POST, introspectionUri);
        };
    }

    private HttpHeaders requestHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        return headers;
    }

    private MultiValueMap<String, String> requestBody(String token) {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("token", token);
        return body;
    }

    @Override
    public OAuth2AuthenticatedPrincipal introspect(String token) {
        RequestEntity<?> requestEntity = this.requestEntityConverter.convert(token);
        if (requestEntity == null) {
            throw new OAuth2IntrospectionException("requestEntityConverter returned a null entity");
        } else {
            TokenInfoDto tokenInfo = makeRequest(requestEntity);
            if(!tokenInfo.getActive()) {
                log.trace("Did not validate token since it is inactive");
                throw new BadOpaqueTokenException("Provided token isn't active");
            }
            return new CustomOAuth2AuthenticatedPrincipal(tokenInfo);
        }
    }

    /**
     * Sets the {@link Converter} used for converting the OAuth 2.0 access token to a
     * {@link RequestEntity} representation of the OAuth 2.0 token introspection request.
     *
     * @param requestEntityConverter the {@link Converter} used for converting to a
     *                               {@link RequestEntity} representation of the token introspection request
     */
    public void setRequestEntityConverter(Converter<String, RequestEntity<?>> requestEntityConverter) {
        Assert.notNull(requestEntityConverter, "requestEntityConverter cannot be null");
        this.requestEntityConverter = requestEntityConverter;
    }

    private TokenInfoDto makeRequest(RequestEntity<?> requestEntity) {
        try {
            return this.restOperations.postForObject(requestEntity.getUrl(), requestEntity, TokenInfoDto.class);
        } catch (Exception ex) {
            throw new OAuth2IntrospectionException(ex.getMessage(), ex);
        }
    }

    private Map<String, Object> adaptToNimbusResponse(ResponseEntity<Map<String, Object>> responseEntity) {
        if (responseEntity.getStatusCode() != HttpStatus.OK) {
            throw new OAuth2IntrospectionException(
                    "Introspection endpoint responded with " + responseEntity.getStatusCode());
        }
        Map<String, Object> claims = responseEntity.getBody();
        // relying solely on the authorization server to validate this token (not checking
        // 'exp', for example)
        if (claims == null) {
            return Collections.emptyMap();
        }

        boolean active = (boolean) claims.compute(OAuth2TokenIntrospectionClaimNames.ACTIVE, (k, v) -> {
            if (v instanceof String) {
                return Boolean.parseBoolean((String) v);
            }
            if (v instanceof Boolean) {
                return v;
            }
            return false;
        });
        if (!active) {
            this.logger.trace("Did not validate token since it is inactive");
            throw new BadOpaqueTokenException("Provided token isn't active");
        }
        return claims;
    }

    private ArrayListFromStringClaimAccessor convertClaimsSet(Map<String, Object> claims) {
        Map<String, Object> converted = new LinkedHashMap<>(claims);
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.AUD, (k, v) -> {
            if (v instanceof String) {
                return Collections.singletonList(v);
            }
            return v;
        });
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.CLIENT_ID, (k, v) -> v.toString());
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.EXP,
                (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.IAT,
                (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));
        // RFC-7662 page 7 directs users to RFC-7519 for defining the values of these
        // issuer fields.
        // https://datatracker.ietf.org/doc/html/rfc7662#page-7
        //
        // RFC-7519 page 9 defines issuer fields as being 'case-sensitive' strings
        // containing
        // a 'StringOrURI', which is defined on page 5 as being any string, but strings
        // containing ':'
        // should be treated as valid URIs.
        // https://datatracker.ietf.org/doc/html/rfc7519#section-2
        //
        // It is not defined however as to whether-or-not normalized URIs should be
        // treated as the same literal
        // value. It only defines validation itself, so to avoid potential ambiguity or
        // unwanted side effects that
        // may be awkward to debug, we do not want to manipulate this value. Previous
        // versions of Spring Security
        // would *only* allow valid URLs, which is not what we wish to achieve here.
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.ISS, (k, v) -> v.toString());
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.NBF,
                (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));
        converted.computeIfPresent(OAuth2TokenIntrospectionClaimNames.SCOPE,
                (k, v) -> (v instanceof String s) ? new ArrayListFromString(s.split(" ")) : v);
        return () -> converted;
    }

    public void setAuthenticationConverter(
            Converter<OAuth2TokenIntrospectionClaimAccessor, ? extends OAuth2AuthenticatedPrincipal> authenticationConverter) {
        Assert.notNull(authenticationConverter, "converter cannot be null");
        this.authenticationConverter = authenticationConverter;
    }

    private OAuth2IntrospectionAuthenticatedPrincipal defaultAuthenticationConverter(
            OAuth2TokenIntrospectionClaimAccessor accessor) {
        Collection<GrantedAuthority> authorities = authorities(accessor.getScopes());
        return new OAuth2IntrospectionAuthenticatedPrincipal(accessor.getClaims(), authorities);
    }

    private Collection<GrantedAuthority> authorities(List<String> scopes) {
        if (!(scopes instanceof ArrayListFromString)) {
            return Collections.emptyList();
        }
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        for (String scope : scopes) {
            authorities.add(new SimpleGrantedAuthority(AUTHORITY_PREFIX + scope));
        }
        return authorities;
    }

    public static Builder withIntrospectionUri(String introspectionUri) {
        Assert.notNull(introspectionUri, "introspectionUri cannot be null");
        return new Builder(introspectionUri);
    }

    // gh-7563
    private static final class ArrayListFromString extends ArrayList<String> {

        @Serial
        private static final long serialVersionUID = -1804103555781637109L;

        ArrayListFromString(String... elements) {
            super(Arrays.asList(elements));
        }

    }

    // gh-15165
    private interface ArrayListFromStringClaimAccessor extends OAuth2TokenIntrospectionClaimAccessor {

        @Override
        default List<String> getScopes() {
            Object value = getClaims().get(OAuth2TokenIntrospectionClaimNames.SCOPE);
            if (value instanceof ArrayListFromString list) {
                return list;
            }
            return OAuth2TokenIntrospectionClaimAccessor.super.getScopes();
        }

    }

    public static final class Builder {

        private final String introspectionUri;

        private String clientId;

        private String clientSecret;

        private AbstractJackson2HttpMessageConverter messageConverter;

        private Builder(String introspectionUri) {
            this.introspectionUri = introspectionUri;
        }

        public Builder clientId(String clientId) {
            Assert.notNull(clientId, "clientId cannot be null");
            this.clientId = URLEncoder.encode(clientId, StandardCharsets.UTF_8);
            return this;
        }

        public Builder clientSecret(String clientSecret) {
            Assert.notNull(clientSecret, "clientSecret cannot be null");
            this.clientSecret = URLEncoder.encode(clientSecret, StandardCharsets.UTF_8);
            return this;
        }


        public Builder messageConverter(AbstractJackson2HttpMessageConverter messageConverter) {
            Assert.notNull(clientSecret, "clientSecret cannot be null");
            this.messageConverter = messageConverter;
            return this;
        }

        public CustomSpringTokenIntrospection build() {
            RestTemplate restTemplate = new RestTemplate();
            if (Objects.nonNull(this.messageConverter)) restTemplate.getMessageConverters().add(this.messageConverter);
            restTemplate.getInterceptors().add(new BasicAuthenticationInterceptor(this.clientId, this.clientSecret));
            return new CustomSpringTokenIntrospection(this.introspectionUri, restTemplate);
        }

    }

}
