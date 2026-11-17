package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DecompteDeLicences;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Consultation du décompte des licences.
 *
 * <p>Ce qui est éprouvé ici n'est pas l'arithmétique — elle vit dans le domaine et y est testée —
 * mais qui a le droit de la lire, et sur quelle période.
 */
@DisplayName("Consulter les licences")
class ConsulterLesLicencesTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-24T12:00:00Z");

    private DepotsEnMemoire.Comptes comptes;
    private ConsulterLesLicences consulter;

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("qui", CIUSSS, Set.of(), Set.of(roles));
    }

    private static CompteUtilisateur compte(String identifiant, Role role, boolean actif,
                                            Instant derniereConnexion) {
        return CompteUtilisateur.reconstituer(identifiant, identifiant, CIUSSS, "Personne",
                Set.of(role), MAINTENANT.minus(Duration.ofDays(400)),
                new CompteUtilisateur.EtatPersiste("empreinte", actif, 0, null, derniereConnexion,
                        false));
    }

    @BeforeEach
    void preparer() {
        comptes = new DepotsEnMemoire.Comptes()
                .avec(compte("infirmiere", Role.ROLE_TS_INTERVENANT, true, MAINTENANT))
                .avec(compte("magasinier", Role.ROLE_TS_PARC, true,
                        MAINTENANT.minus(Duration.ofDays(90))))
                .avec(compte("partie", Role.ROLE_TS_INTERVENANT, false, MAINTENANT))
                .avec(compte("usager", Role.ROLE_TS_USAGER, true, MAINTENANT));

        consulter = new ConsulterLesLicences(comptes, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("la période par défaut est de trente jours")
    void periodeParDefaut() {
        // Trente jours, et non sept : un intervenant en rotation de garde ne se connecte pas chaque
        // semaine, et une fenêtre courte porterait son poste libre alors qu'il est bien occupé.
        DecompteDeLicences decompte = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE), null);

        assertThat(decompte.joursDeReference()).isEqualTo(30);
        assertThat(decompte.postesOuverts()).isEqualTo(2);
        assertThat(decompte.postesOccupes()).isEqualTo(1);
        assertThat(decompte.postesSuspendus()).isEqualTo(1);
        assertThat(decompte.postesInutilises()).isEqualTo(1);
    }

    @Test
    @DisplayName("une autre période recalcule sur les mêmes faits")
    void periodeChoisie() {
        DecompteDeLicences large = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE),
                Duration.ofDays(120));

        assertThat(large.postesOccupes())
                .as("sur cent vingt jours, la connexion vieille de trois mois compte")
                .isEqualTo(2);
        assertThat(large.postesInutilises()).isZero();
    }

    @Test
    @DisplayName("le pilotage, l'extraction et l'administration des comptes y ont accès")
    void habilitationsAcceptees() {
        for (Role role : new Role[] {Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION,
                Role.ROLE_TS_ADMINISTRATION}) {
            assertThat(consulter.executer(contexte(role), null).postesOuverts()).isEqualTo(2);
        }
    }

    @Test
    @DisplayName("un intervenant ne lit pas le décompte des postes")
    void intervenantRefuse() {
        /*
         * Le compteur est une donnée de gestion, non de soin. Il est distinct de la volumétrie
         * clinique pour cette seule raison : les fondre aurait ouvert l'un par l'habilitation de
         * l'autre, sans que personne ne le décide.
         */
        assertThatThrownBy(() -> consulter.executer(contexte(Role.ROLE_TS_INTERVENANT), null))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> consulter.executer(contexte(Role.ROLE_TS_USAGER), null))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("la borne maximale est acceptée : c'est au-delà qu'on refuse")
    void borneAcceptee() {
        // Quatre cents jours exactement couvrent les quatorze mois d'évaluation plus la clôture.
        // Refuser cette valeur rendrait le bilan de fin de projet impossible à produire.
        assertThat(consulter.executer(contexte(Role.ROLE_TS_PILOTAGE), Duration.ofDays(400))
                .joursDeReference()).isEqualTo(400);
    }

    @Test
    @DisplayName("une période démesurée est refusée")
    void periodeDemesuree() {
        // Sans borne, « depuis toujours » deviendrait la période par défaut de fait, et le chiffre
        // ne dirait plus rien de la consommation courante.
        assertThatThrownBy(() -> consulter.executer(contexte(Role.ROLE_TS_PILOTAGE),
                Duration.ofDays(401)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("400");
    }

    @Test
    @DisplayName("le décompte ne franchit pas la frontière de l'établissement")
    void cloisonnement() {
        DepotsEnMemoire.Comptes voisins = new DepotsEnMemoire.Comptes();
        voisins.avec(CompteUtilisateur.reconstituer("ailleurs", "ailleurs",
                new IdentifiantEtablissement("SQ-MTL"), "Personne",
                Set.of(Role.ROLE_TS_INTERVENANT), MAINTENANT.minus(Duration.ofDays(400)),
                new CompteUtilisateur.EtatPersiste("empreinte", true, 0, null, MAINTENANT, false)));

        ConsulterLesLicences ailleurs =
                new ConsulterLesLicences(voisins, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThat(ailleurs.executer(contexte(Role.ROLE_TS_PILOTAGE), null).postesOuverts())
                .as("un établissement ne paie jamais les accès du voisin")
                .isZero();
    }
}
