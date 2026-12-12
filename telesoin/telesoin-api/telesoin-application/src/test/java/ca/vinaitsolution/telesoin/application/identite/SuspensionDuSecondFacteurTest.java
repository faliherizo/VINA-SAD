package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Suspension datée du second facteur imposé (devis 18.5)")
class SuspensionDuSecondFacteurTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-01T03:00:00Z");
    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");

    private static final DepotAccesLocaux AUCUN_ACCES_LOCAL = new DepotAccesLocaux() {
        @Override
        public Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte) {
            return Optional.empty();
        }

        @Override
        public List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement) {
            return List.of();
        }

        @Override
        public void enregistrer(AccesLocalAutorise acces) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar, Instant retireLe) {
            throw new UnsupportedOperationException();
        }
    };

    private static final CompteUtilisateur EXPLOITATION = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
            "exploitation", null, SQ_CN, "Exploitation", Set.of(Role.ROLE_TS_SUPER_ADMIN), "empreinte", false),
            MAINTENANT);

    private static final CompteUtilisateur PARTENAIRE = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
            "partenaire.eesad", null, SQ_CN, "Partenaire", Set.of(Role.ROLE_TS_PARTENAIRE), "empreinte", false),
            MAINTENANT);

    private static final CompteUtilisateur INTERVENANTE = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
            "inf.tremblay", null, SQ_CN, "Julie", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT);

    private static ReglesDeConnexion regles(SuspensionDuSecondFacteur suspension) {
        return new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL, true,
                suspension);
    }

    @Test
    @DisplayName("sans suspension, le compte privilégié doit enrôler son second facteur")
    void sansSuspension() {
        assertThat(regles(SuspensionDuSecondFacteur.AUCUNE).imposeLeSecondFacteur(EXPLOITATION, MAINTENANT)).isTrue();
        assertThat(new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL,
                true).imposeLeSecondFacteur(EXPLOITATION, MAINTENANT)).isTrue();
        assertThat(new SuspensionDuSecondFacteur(null)).isEqualTo(SuspensionDuSecondFacteur.AUCUNE);
    }

    @Test
    @DisplayName("suspendu, l'enrôlement n'est plus exigé; à l'échéance, l'obligation revient d'elle-même")
    void suspendueJusquaSonEcheance() {
        Instant echeance = MAINTENANT.plus(Duration.ofDays(7));
        ReglesDeConnexion suspendues = regles(SuspensionDuSecondFacteur.jusqua(echeance, MAINTENANT));

        assertThat(suspendues.imposeLeSecondFacteur(EXPLOITATION, MAINTENANT)).isFalse();
        assertThat(suspendues.imposeLeSecondFacteur(EXPLOITATION, echeance.minusSeconds(1))).isFalse();
        assertThat(suspendues.imposeLeSecondFacteur(EXPLOITATION, echeance)).isTrue();
    }

    @Test
    @DisplayName("US-624 (Q16) : aucune suspension ne dispense le partenaire externe d'enrôler son second facteur")
    void partenaireJamaisDispense() {
        ReglesDeConnexion suspendues = regles(SuspensionDuSecondFacteur.jusqua(MAINTENANT.plus(Duration.ofDays(7)),
                MAINTENANT));

        assertThat(suspendues.imposeLeSecondFacteur(PARTENAIRE, MAINTENANT)).isTrue();
        assertThat(regles(SuspensionDuSecondFacteur.AUCUNE).imposeLeSecondFacteur(PARTENAIRE, MAINTENANT)).isTrue();
        assertThat(regles(SuspensionDuSecondFacteur.AUCUNE).imposeLeSecondFacteur(INTERVENANTE, MAINTENANT)).isFalse();
        assertThat(new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL,
                false).imposeLeSecondFacteur(PARTENAIRE, MAINTENANT)).as("profil d'essai seulement").isFalse();
    }

    @Test
    @DisplayName("au plus 14 jours : au-delà, la suspension est refusée")
    void auPlusQuatorzeJours() {
        assertThat(SuspensionDuSecondFacteur.jusqua(MAINTENANT.plus(SuspensionDuSecondFacteur.DUREE_MAXIMALE),
                MAINTENANT).estEnCoursA(MAINTENANT)).isTrue();
        assertThatThrownBy(() -> SuspensionDuSecondFacteur.jusqua(
                MAINTENANT.plus(SuspensionDuSecondFacteur.DUREE_MAXIMALE).plusSeconds(1), MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("La suspension du second facteur dure au plus 14 jours.");
    }

    @Test
    @DisplayName("US-643 — le facteur imposé à l'ouverture d'un compte l'est toujours, même hors obligation et suspendue")
    void imposeALOuverture() {
        CompteUtilisateur usager = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("u7kq-3mpx-9w",
                "00000643-0000-4000-8000-000000000001", SQ_CN, "Rita Tremblay", Set.of(Role.ROLE_TS_USAGER),
                "empreinte", false), MAINTENANT);
        ImpositionsDuSecondFacteur impose = compte -> compte.identifiant().equals("u7kq-3mpx-9w");
        SuspensionDuSecondFacteur suspendue = new SuspensionDuSecondFacteur(java.util.Optional.of(MAINTENANT.plusSeconds(3600)));

        assertThat(new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL,
                false, suspendue, impose).imposeLeSecondFacteur(usager, MAINTENANT)).isTrue();
        assertThat(new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL,
                true, SuspensionDuSecondFacteur.AUCUNE, ImpositionsDuSecondFacteur.AUCUNE)
                .imposeLeSecondFacteur(usager, MAINTENANT)).isFalse();
        assertThat(ImpositionsDuSecondFacteur.AUCUNE.imposeA(usager)).isFalse();
    }
}
