package ca.vinaitsolution.telesoin.domain.clientexterne;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Client externe de l'API d'échange (critères 8.4 et 19.2, ADR-0096)")
class ClientExterneTest {

    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final Trace ADMIN = new Trace("admin", MIDI);
    private static final String EMPREINTE = "q3Lr0dYlqQ2WcJ3x4oGxv0Sx0Yw5mKJk1oQ0cM8JY3E";

    private static ClientExterne client(Set<ScopeDEchange> scopes, boolean liaison) {
        return new ClientExterne(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                new IdentifiantDeClient("partenaire-alpha"), " svc.alpha ", scopes, liaison, ADMIN, null);
    }

    @Test
    @DisplayName("n'accorde que les scopes à la fois demandés par le jeton et accordés par l'établissement")
    void scopesAccordes() {
        ClientExterne alpha = client(EnumSet.of(ScopeDEchange.DEMANDES_LIRE, ScopeDEchange.PIECES_DEPOSER), false);

        assertThat(alpha.compte()).isEqualTo("svc.alpha");
        assertThat(alpha.estActif()).isTrue();
        assertThat(alpha.admettre(List.of("telesoin.demandes.lire", "telesoin.mandats.echanger", "inconnu", "openid"),
                Optional.empty(), Optional.empty())).containsExactly(ScopeDEchange.DEMANDES_LIRE);
        assertThat(alpha.admettre(null, Optional.empty(), Optional.empty())).isEmpty();
        assertThat(alpha.admettre(List.of(), Optional.empty(), Optional.of(EMPREINTE)))
                .as("un certificat présenté sans jeton lié ne change rien").isEmpty();
    }

    @Test
    @DisplayName("un client révoqué n'est plus admis, et ne se révoque qu'une fois, motif à l'appui")
    void revocation() {
        ClientExterne alpha = client(EnumSet.of(ScopeDEchange.DEMANDES_LIRE), false);
        ClientExterne revoque = alpha.revoquer(new Revocation(new Trace("admin", MIDI.plusSeconds(60)), " fin "));

        assertThat(revoque.estActif()).isFalse();
        assertThat(revoque.revocation()).get().extracting(Revocation::motif).isEqualTo("fin");
        assertThatThrownBy(() -> revoque.admettre(List.of("telesoin.demandes.lire"), Optional.empty(),
                Optional.empty())).isInstanceOf(JetonRefuse.class).extracting("motif").isEqualTo(JetonRefuse.Motif.CLIENT_REVOQUE);
        assertThatThrownBy(() -> revoque.revoquer(new Revocation(ADMIN, "encore")))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Revocation(ADMIN, " ")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Revocation(ADMIN, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Revocation(ADMIN, "x".repeat(501))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("RFC 8705 : un jeton lié n'est admis qu'avec son certificat; la liaison exigée refuse un jeton non lié")
    void liaisonAuCertificat() {
        ClientExterne libre = client(EnumSet.of(ScopeDEchange.DEMANDES_LIRE), false);
        ClientExterne lie = client(EnumSet.of(ScopeDEchange.DEMANDES_LIRE), true);
        List<String> lire = List.of("telesoin.demandes.lire");

        assertThat(libre.admettre(lire, Optional.of(EMPREINTE), Optional.of(EMPREINTE))).hasSize(1);
        assertThat(lie.admettre(lire, Optional.of(EMPREINTE), Optional.of(EMPREINTE))).hasSize(1);
        assertThatThrownBy(() -> libre.admettre(lire, Optional.of(EMPREINTE), Optional.empty()))
                .isInstanceOf(JetonRefuse.class).extracting("motif").isEqualTo(JetonRefuse.Motif.CERTIFICAT_DIFFERENT);
        assertThatThrownBy(() -> libre.admettre(lire, Optional.of(EMPREINTE), Optional.of(EMPREINTE + "x")))
                .isInstanceOf(JetonRefuse.class);
        assertThatThrownBy(() -> lie.admettre(lire, Optional.empty(), Optional.of(EMPREINTE)))
                .isInstanceOf(JetonRefuse.class).extracting("motif").isEqualTo(JetonRefuse.Motif.JETON_NON_LIE);
    }

    @Test
    @DisplayName("refuse un enregistrement sans compte, sans scope, ou au geste anonyme")
    void enregistrementValide() {
        assertThatThrownBy(() -> new ClientExterne(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                new IdentifiantDeClient("a"), " ", Set.of(ScopeDEchange.DEMANDES_LIRE), false, ADMIN, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte de service");
        assertThatThrownBy(() -> new ClientExterne(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                new IdentifiantDeClient("a"), null, Set.of(ScopeDEchange.DEMANDES_LIRE), false, ADMIN, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ClientExterne(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                new IdentifiantDeClient("a"), "x".repeat(129), Set.of(ScopeDEchange.DEMANDES_LIRE), false, ADMIN,
                Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> client(Set.of(), false)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("scope");
        assertThatThrownBy(() -> client(null, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Trace(" ", MIDI)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Trace(null, MIDI)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Trace("admin", null)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("l'identifiant de client est borné et sans caractère de commande; les scopes ont un code stable")
    void identifiantEtScopes() {
        assertThat(new IdentifiantDeClient(" svc:alpha@cisss/01_x-y ").valeur()).isEqualTo("svc:alpha@cisss/01_x-y");
        assertThat(new IdentifiantDeClient("abc")).hasToString("abc");
        assertThatThrownBy(() -> new IdentifiantDeClient(null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new IdentifiantDeClient("a b")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new IdentifiantDeClient("x".repeat(256))).isInstanceOf(RegleMetierViolee.class);
        assertThat(ScopeDEchange.deCode("telesoin.pieces.deposer")).contains(ScopeDEchange.PIECES_DEPOSER);
        assertThat(ScopeDEchange.deCode("telesoin.inconnu")).isEmpty();
        for (ScopeDEchange scope : ScopeDEchange.values()) {
            assertThat(scope.code()).startsWith("telesoin.");
            assertThat(scope.libelle()).isNotBlank();
        }
        assertThat(new JetonRefuse(JetonRefuse.Motif.CLIENT_INCONNU)).hasMessage("Jeton refusé : CLIENT_INCONNU");
    }
}
