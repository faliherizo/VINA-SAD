package ca.vinaitsolution.telesoin.application.bdd.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.identite.CumulDesRolesDeDepart;
import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.PlafondDesLicences;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.identite.ReglesDesComptes;
import ca.vinaitsolution.telesoin.domain.identite.CompteDUsagerParInvitation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Étapes de « Le compte d'un usager ne s'ouvre pas à l'écran des comptes » (US-641, CE-01 à CE-04), sur doubles. */
public class EtapesDuCompteDUsagerHorsEcran {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-12T15:00:00Z"), ZoneOffset.UTC);
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";

    /** Empreinte d'essai lisible : BCrypt n'a rien à prouver ici. */
    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String motDePasseEnClair) {
            return "empreinte:" + motDePasseEnClair;
        }

        @Override
        public boolean correspond(String motDePasseEnClair, String empreinte) {
            return ("empreinte:" + motDePasseEnClair).equals(empreinte);
        }
    };

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private GererLesComptes gererLesComptes;
    private ContexteAutorisation administration;
    private RuntimeException refus;

    @Etantdonné("l'administration des comptes de la Capitale-Nationale")
    public void administration() {
        gererLesComptes = new GererLesComptes(comptes, EMPREINTES,
                new ReglesDesComptes(new PolitiqueDesMotsDePasse(new ParametresDEssai().lecture(), EMPREINTES),
                        new PlafondDesLicences(new ContratsEnMemoire(), new ContratsEnMemoire()),
                        new CumulDesRolesDeDepart(new ChargementDesRoles(List.of(), new RolesEnMemoire(),
                                UUID::randomUUID, HORLOGE), new IncompatibilitesEnMemoire())),
                HORLOGE);
        administration = new ContexteAutorisation("admin.capitale", ICI, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    @Quand("l'administration ouvre le compte {string} aux rôles {string}")
    public void ouvre(String identifiant, String roles) {
        Set<String> codes = Arrays.stream(roles.split(",")).map(String::strip).collect(Collectors.toSet());
        try {
            gererLesComptes.creer(administration,
                    new GererLesComptes.Creation(identifiant, "Personne essayée", codes, MOT_DE_PASSE));
        } catch (CompteDUsagerParInvitation refuse) {
            refus = refuse;
        }
    }

    @Alors("l'ouverture du compte est refusée en nommant {string}")
    public void refusee(String extrait) {
        assertThat(refus).isInstanceOf(CompteDUsagerParInvitation.class).hasMessageContaining(extrait);
    }

    @Alors("aucun compte {string} n'existe")
    public void aucunCompte(String identifiant) {
        assertThat(comptes.parIdentifiantDeConnexion(identifiant)).isEmpty();
    }

    @Alors("le compte {string} est ouvert, son identité métier égale à son identifiant")
    public void ouvert(String identifiant) {
        assertThat(refus).isNull();
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(identifiant).orElseThrow();
        assertThat(compte.identifiantMetier()).isEqualTo(identifiant);
        assertThat(compte.etablissement()).isEqualTo(ICI);
    }
}
