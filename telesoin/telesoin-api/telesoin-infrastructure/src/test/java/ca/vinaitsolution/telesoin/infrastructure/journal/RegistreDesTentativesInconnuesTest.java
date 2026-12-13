package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ClesDesTentativesRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.TentativesSurCompteInconnuRepository;
import java.nio.charset.StandardCharsets;
import java.security.Provider;
import java.security.SecureRandom;
import java.security.Security;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

/**
 * Le registre des tentatives sur compte inconnu (Devis 18.13, US-474, US-508; ADR-0229) face à ce que les SGBD ne
 * provoquent pas à la demande : une clé à tirer, une autre instance qui la tire au même instant, une JVM sans
 * HMAC-SHA256. L'écriture et la lecture par période elles-mêmes sont éprouvées sur PostgreSQL et SQL Server
 * ({@code ContratDesRolesEtDesCles}).
 */
@DisplayName("Registre des tentatives sur compte inconnu : empreinte, tirage de la clé, HMAC, page (US-474, US-508)")
class RegistreDesTentativesInconnuesTest {

    private static final String CLE = "0f".repeat(32);
    private static final String CLE_DEVANCIERE = "ab".repeat(32);
    private static final UUID IDENTIFIANT = UUID.fromString("00000000-0000-0000-0000-000000000474");
    private static final Instant LE = Instant.parse("2026-11-19T12:00:00Z");

    private final TentativesSurCompteInconnuRepository tentatives = mock(TentativesSurCompteInconnuRepository.class);
    private final ClesDesTentativesRepository cles = mock(ClesDesTentativesRepository.class);

    private RegistreDesTentativesInconnues registre(SecureRandom alea) {
        return new RegistreDesTentativesInconnues(tentatives, cles, alea, () -> IDENTIFIANT);
    }

    /** Un aléa qui rend toujours les mêmes octets : la clé qu'il tire est connue d'avance. */
    private static SecureRandom aleaFixe(byte octet) {
        return new SecureRandom() {
            @Override
            public void nextBytes(byte[] octets) {
                Arrays.fill(octets, octet);
            }
        };
    }

    private static String hmac(String cle, String identifiant) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(HexFormat.of().parseHex(cle), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(identifiant.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("l'empreinte est le HMAC de l'identifiant normalisé, sous la clé de la base; seule elle est consignée")
    void empreinteNormaliseeEtConsignee() throws Exception {
        when(cles.cle()).thenReturn(Optional.of(CLE));
        RegistreDesTentativesInconnues registre = registre(aleaFixe((byte) 1));

        String premiere = registre.consigner(" Personne.X ", "mot-de-passe", LE);
        String seconde = registre.consigner("personne.x", "mot-de-passe", LE);

        assertThat(premiere).isEqualTo(hmac(CLE, "personne.x")).isEqualTo(seconde).doesNotContain("personne");
        assertThat(registre.consigner(null, "federation", LE)).isEqualTo(hmac(CLE, ""));
        verify(tentatives).consigner(IDENTIFIANT, LE, hmac(CLE, ""), "federation");
        verify(cles, never()).tirerSiAbsente(anyString());
    }

    @Test
    @DisplayName("sans clé en base, la clé tirée est inscrite puis relue : c'est elle qui signe l'empreinte")
    void premiereCleTiree() throws Exception {
        String tiree = "07".repeat(32);
        when(cles.cle()).thenReturn(Optional.empty(), Optional.of(tiree));

        String empreinte = registre(aleaFixe((byte) 7)).consigner("personne.x", "mot-de-passe", LE);

        verify(cles).tirerSiAbsente(tiree);
        assertThat(empreinte).isEqualTo(hmac(tiree, "personne.x"));
    }

    @Test
    @DisplayName("devancée au même instant par une autre instance, elle garde la clé de l'autre et n'échoue pas")
    void tirageConcurrent() throws Exception {
        when(cles.cle()).thenReturn(Optional.empty(), Optional.of(CLE_DEVANCIERE));
        doThrow(new DataIntegrityViolationException("cle_des_tentatives_pkey")).when(cles).tirerSiAbsente(anyString());

        String empreinte = registre(aleaFixe((byte) 9)).consigner(" Personne.X ", "mot-de-passe", LE);

        assertThat(empreinte).isEqualTo(hmac(CLE_DEVANCIERE, "personne.x"));
        verify(tentatives).consigner(IDENTIFIANT, LE, empreinte, "mot-de-passe");
    }

    @Test
    @DisplayName("sans HMAC-SHA256 dans la JVM, la tentative échoue à grand bruit plutôt que d'être consignée en clair")
    void hmacAbsent() {
        when(cles.cle()).thenReturn(Optional.of(CLE));
        RegistreDesTentativesInconnues registre = registre(aleaFixe((byte) 1));
        Provider[] tous = Security.getProviders();
        List<Provider> fournisseursHmac = Arrays.asList(Security.getProviders("Mac.HmacSHA256"));
        fournisseursHmac.forEach(fournisseur -> Security.removeProvider(fournisseur.getName()));
        try {
            assertThatThrownBy(() -> registre.consigner("personne.x", "mot-de-passe", LE))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("HMAC-SHA256");
        } finally {
            for (int rang = 0; rang < tous.length; rang++) {
                if (fournisseursHmac.contains(tous[rang])) {
                    Security.insertProviderAt(tous[rang], rang + 1);
                }
            }
        }

        assertThat(Security.getProviders()).containsExactly(tous);
        verify(tentatives, never()).consigner(any(), any(), any(), any());
    }

    @Test
    @DisplayName("la période se lit page par page; sa fin est ramenée à la microseconde, précision de la base")
    void pendantUnePeriode() {
        Instant debut = Instant.parse("2026-11-18T05:00:00Z");
        Instant fin = Instant.parse("2026-11-19T04:59:59.999999999Z");
        Instant finEnBase = Instant.parse("2026-11-19T04:59:59.999999Z");
        TentativeSurCompteInconnu tentative = new TentativeSurCompteInconnu(IDENTIFIANT, LE, "e".repeat(64),
                "mot-de-passe", 3);
        when(tentatives.countBySurvenueABetween(debut, finEnBase)).thenReturn(201L);
        when(tentatives.pendant(debut, finEnBase, PageRequest.of(1, 200))).thenReturn(List.of(tentative));

        Page<TentativeSurCompteInconnu> page = registre(aleaFixe((byte) 1))
                .pendant(new FenetreTemporelle(debut, fin), new Pagination(1, 200));

        assertThat(page.elements()).containsExactly(tentative);
        assertThat(page.total()).isEqualTo(201);
        assertThat(page.numeroPage()).isOne();
    }
}
