package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.lang.reflect.Field;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Identifiants, clés composites et représentation textuelle des entités JPA du lot h-7 (identité, accès et sécurité
 * applicative; US-609-h7, ADR-0229), que les SGBD n'éprouvent pas : l'identifiant que Spring Data voit est celui de la
 * clé primaire; une clé composite vaut par ses seules composantes; aucune entité ne laisse voir un secret, une
 * enveloppe ou une empreinte dans sa représentation textuelle. L'écriture et la relecture elles-mêmes sont éprouvées
 * par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA de l'identité et des accès : identifiant, clés composites, aucun secret affiché")
class EntitesDeLIdentiteEtDesAccesJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();
    private static final Instant LE = Instant.parse("2026-11-02T14:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("H7-ICI");

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        Field champ = ligne.getClass().getDeclaredField(nom);
        champ.setAccessible(true);
        champ.set(ligne, valeur);
        return ligne;
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        assertThat(avec(new MouvementDeChampDExerciceJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ClientExterneJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new IncompatibiliteDePermissionsJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new MouvementDAttributionDeRoleJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new EvenementDeCleJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(ConfigurationDeFederationJpa.de(ICI).getId()).isEqualTo("H7-ICI");
        assertThat(CleDesTentativesJpa.tiree("ab".repeat(32)).getId()).isEqualTo(CleDesTentativesJpa.RANG);
    }

    @Test
    @DisplayName("la clé des tentatives n'est tirée qu'une fois : déjà inscrite, elle n'est pas réécrite")
    void cleDesTentativesTireeUneFois() {
        ClesDesTentativesRepository cles = mock(ClesDesTentativesRepository.class, CALLS_REAL_METHODS);
        doReturn(true).when(cles).existsById(CleDesTentativesJpa.RANG);

        cles.tirerSiAbsente("ab".repeat(32));

        verify(cles, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("une clé composite vaut par ses composantes, toutes et rien qu'elles")
    void clesComposites() {
        assertThat(AccesLocalAutoriseJpa.du(ICI, "inf.roy").getId()).isEqualTo(new AccesLocalAutoriseJpa.Cle("H7-ICI",
                "inf.roy")).hasSameHashCodeAs(new AccesLocalAutoriseJpa.Cle("H7-ICI", "inf.roy"))
                .isNotEqualTo(new AccesLocalAutoriseJpa.Cle("H7-AILLEURS", "inf.roy"))
                .isNotEqualTo(new AccesLocalAutoriseJpa.Cle("H7-ICI", "inf.gagnon")).isNotEqualTo("H7-ICI");
        assertThat(new AccesLocalAutoriseJpa.Cle()).isEqualTo(new AccesLocalAutoriseJpa.Cle());

        LiaisonInstitutionnelleJpa.Cle liaison = new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://idp", "sub", LE);
        assertThat(liaison).isEqualTo(new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://idp", "sub", LE))
                .hasSameHashCodeAs(new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://idp", "sub", LE))
                .isNotEqualTo(new LiaisonInstitutionnelleJpa.Cle("H7-AILLEURS", "https://idp", "sub", LE))
                .isNotEqualTo(new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://autre", "sub", LE))
                .isNotEqualTo(new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://idp", "autre", LE))
                .isNotEqualTo(new LiaisonInstitutionnelleJpa.Cle("H7-ICI", "https://idp", "sub", LE.plusSeconds(1)))
                .isNotEqualTo(UN);
        assertThat(new LiaisonInstitutionnelleJpa.Cle()).isEqualTo(new LiaisonInstitutionnelleJpa.Cle());
        assertThat(new LiaisonInstitutionnelleJpa().getId()).isEqualTo(new LiaisonInstitutionnelleJpa.Cle());

        assertThat(new VersionDeRoleJpa.Cle(UN, 1)).isEqualTo(new VersionDeRoleJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new VersionDeRoleJpa.Cle(UN, 1)).isNotEqualTo(new VersionDeRoleJpa.Cle(DEUX, 1))
                .isNotEqualTo(new VersionDeRoleJpa.Cle(UN, 2)).isNotEqualTo(UN);
        assertThat(new VersionDeRoleJpa.Cle()).isEqualTo(new VersionDeRoleJpa.Cle());
        assertThat(new VersionDeRoleJpa().getId()).isEqualTo(new VersionDeRoleJpa.Cle(null, 0));

        assertThat(new SelEnveloppeJpa.Cle("H7-ICI", 1)).isEqualTo(new SelEnveloppeJpa.Cle("H7-ICI", 1))
                .hasSameHashCodeAs(new SelEnveloppeJpa.Cle("H7-ICI", 1))
                .isNotEqualTo(new SelEnveloppeJpa.Cle("H7-AILLEURS", 1))
                .isNotEqualTo(new SelEnveloppeJpa.Cle("H7-ICI", 2)).isNotEqualTo("H7-ICI");
        assertThat(new SelEnveloppeJpa.Cle()).isEqualTo(new SelEnveloppeJpa.Cle());
    }

    @Test
    @DisplayName("ni la clé des tentatives, ni l'enveloppe du sel, ni la référence du secret, ni une empreinte ne "
            + "paraissent dans la représentation textuelle d'une entité")
    void aucunSecretAffiche() throws ReflectiveOperationException {
        String cle = "c0ffee".repeat(10) + "abcd";
        byte[] enveloppe = {42, 43, 44, 45};
        String empreinte = "e1".repeat(32);
        ConfigurationDeFederation federation = new ConfigurationDeFederation(ICI, "Entra", URI.create("https://idp"),
                "client-h7", new ReferenceDeSecret("env:SECRET_FEDERATION_H7"), "preferred_username",
                List.of("profile"), "Approuvé par l'organisme", true, true, "admin", LE,
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, LocataireEntra.ouAucun(null), false);

        List<Object> entites = List.of(CleDesTentativesJpa.tiree(cle),
                SelEnveloppeJpa.de(new SelEnveloppe(ICI, 1, new CleEnveloppee("cle-v1", enveloppe), "systeme", LE)),
                ConfigurationDeFederationJpa.de(ICI).decrire(federation),
                avec(new TentativeSurCompteInconnuJpa(), "empreinte", empreinte));

        assertThat(entites).allSatisfy(entite -> assertThat(entite.toString()).doesNotContain(cle)
                .doesNotContain("SECRET_FEDERATION_H7").doesNotContain(empreinte)
                .doesNotContain(HexFormat.of().formatHex(enveloppe)).doesNotContain("42, 43"));
    }

    @Test
    @DisplayName("aide neutre gardée pour l'historique des réglages (lot h-8) : la signature d'une ligne d'historique")
    void signatureDUneLigneDHistorique() throws SQLException {
        ResultSet ligne = mock(ResultSet.class);
        when(ligne.getString("signe_par")).thenReturn("admin.h7");
        when(ligne.getObject("signe_a", LocalDateTime.class)).thenReturn(LocalDateTime.ofInstant(LE, ZoneOffset.UTC));

        assertThat(SignaturesDeVersionEnBase.lire(ligne)).isEqualTo(new SignatureDeVersion("admin.h7", LE));
    }
}
