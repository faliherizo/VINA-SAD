package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Incompatibilités de permissions et matrice des rôles sur PostgreSQL (critère 18.8; ADR-0082, Liquibase 123). */
@DisplayName("Incompatibilités de permissions sur PostgreSQL (critère 18.8; Liquibase 123)")
class IncompatibilitesDePermissionsSurPostgresTest extends SurPostgresReel {

    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String APPROUVER = "conservation.epurations.approuver";

    @Autowired private DepotIncompatibilitesDePermissions depot;
    @Autowired private ExporterLaMatriceDesRoles matrice;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GererLesEtablissements registre;

    @Test
    @DisplayName("une règle se déclare, se lit dans son seul établissement, se lève sans s'effacer, puis se redéclare")
    void declarerEtLever() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        IncompatibiliteDePermissions regle = new IncompatibiliteDePermissions(UUID.randomUUID(), ici, PROPOSER,
                APPROUVER, "Qui propose n'approuve pas", new SignatureDeVersion("admin", le));

        assertThat(depot.enVigueur(ici)).as("aucune règle n'est semée").isEmpty();
        depot.declarer(regle);
        assertThat(depot.enVigueur(ici)).containsExactly(regle);
        assertThat(depot.enVigueur(ailleurs)).isEmpty();
        assertThatThrownBy(() -> depot.declarer(new IncompatibiliteDePermissions(UUID.randomUUID(), ici, APPROUVER,
                PROPOSER, "Doublon", new SignatureDeVersion("admin", le))))
                .as("une seule règle en vigueur par paire").hasMessageContaining("uq_incompatibilite_permissions_en_vigueur");

        depot.lever(ailleurs, regle.identifiant(), new SignatureDeVersion("intrus", le));
        assertThat(depot.enVigueur(ici)).as("un autre établissement ne lève rien").containsExactly(regle);
        depot.lever(ici, regle.identifiant(), new SignatureDeVersion("admin", le.plusSeconds(60)));
        assertThat(depot.enVigueur(ici)).isEmpty();
        assertThat(jdbc.queryForObject("select levee_par from incompatibilite_permissions where identifiant = ?",
                String.class, regle.identifiant())).as("levée, la règle reste inscrite").isEqualTo("admin");

        IncompatibiliteDePermissions redeclaree = new IncompatibiliteDePermissions(UUID.randomUUID(), ici, PROPOSER,
                APPROUVER, "De nouveau", new SignatureDeVersion("admin", le.plusSeconds(120)));
        depot.declarer(redeclaree);
        assertThat(depot.enVigueur(ici)).containsExactly(redeclaree);
        assertThatThrownBy(() -> jdbc.update("insert into incompatibilite_permissions (identifiant, etablissement, "
                + "premiere, seconde, motif, declaree_par, declaree_le) values (?, ?, 'a', 'a', 'm', 'x', now())",
                UUID.randomUUID(), ici.code())).hasMessageContaining("ck_incompatibilite_permissions_paire");
    }

    @Test
    @DisplayName("la matrice des rôles de départ se calcule sur la base livrée, sans aucune incompatibilité")
    void matriceDeLaBaseLivree() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation administration = new ContexteAutorisation("admin", ici, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

        ExporterLaMatriceDesRoles.VueMatrice vue = matrice.exporter(administration);

        assertThat(vue.entete()).first().isEqualTo("Module");
        assertThat(vue.entete()).contains("ADMINISTRATION — Administration de l'établissement (de départ)");
        List<String> roles = vue.lignes().stream().filter(ligne -> ligne.get(1).equals("identite.roles.administrer"))
                .findFirst().orElseThrow();
        assertThat(roles).contains("X");
        assertThat(vue.lignes()).allSatisfy(ligne -> assertThat(ligne.getLast()).isEmpty());
    }

    @Test
    @DisplayName("US-627 — l'inscription d'un établissement y pose les paires de base, signées « plateforme »")
    void pairesDeBaseALInscription() {
        String code = "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        registre.inscrire(new ContexteAutorisation("exploitation", new IdentifiantEtablissement("SQ-CN"), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN)), new GererLesEtablissements.Inscription(code, "Base " + code));

        assertThat(depot.enVigueur(new IdentifiantEtablissement(code)))
                .extracting(regle -> regle.premiere() + " / " + regle.seconde() + " / " + regle.declaration().par())
                .containsExactlyInAnyOrder("identite.roles.administrer / rapports.donnees.extraire / plateforme",
                        "dossier-sante.dossier.consigner / identite.comptes.gerer / plateforme");
    }
}
