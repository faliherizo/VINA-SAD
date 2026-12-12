package ca.vinaitsolution.telesoin.application.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.SuspensionDuSecondFacteur;
import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Étapes de « Second facteur obligatoire des comptes de partenaires » (US-624, CE-01 et CE-02) : les règles de
 * connexion qui décident de l'enrôlement imposé (ADR-0234). Les étapes du portail et des règles par type
 * (CE-03 à CE-07) sont celles de {@link EtapesDesReglesParType}.
 */
public class EtapesDuSecondFacteurDesPartenaires {

    private static final Instant MAINTENANT = Instant.parse("2027-03-09T15:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    /** Aucun accès local autorisé : seule la règle des rôles décide. */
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

    private SuspensionDuSecondFacteur suspension = SuspensionDuSecondFacteur.AUCUNE;
    private CompteUtilisateur partenaire;

    private static CompteUtilisateur compte(String identifiant, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ICI, identifiant,
                Set.of(role), "empreinte", false), MAINTENANT);
    }

    private ReglesDeConnexion regles() {
        return new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL, true,
                suspension);
    }

    @Etantdonné("un compte de partenaire sans second facteur")
    public void compteDePartenaire() {
        partenaire = compte("eesad.julie", Role.ROLE_TS_PARTENAIRE);
    }

    @Etantdonné("l'exploitation suspend l'enrôlement imposé pour {int} jours")
    public void suspendre(int jours) {
        suspension = SuspensionDuSecondFacteur.jusqua(MAINTENANT.plus(Duration.ofDays(jours)), MAINTENANT);
    }

    @Alors("l'enrôlement du second facteur lui est imposé")
    public void enrolementImpose() {
        assertThat(regles().imposeLeSecondFacteur(partenaire, MAINTENANT)).isTrue();
    }

    @Alors("un compte d'administration en est dispensé pendant la suspension")
    public void administrationDispensee() {
        assertThat(regles().imposeLeSecondFacteur(compte("adm.roy", Role.ROLE_TS_ADMINISTRATION), MAINTENANT))
                .isFalse();
    }
}
