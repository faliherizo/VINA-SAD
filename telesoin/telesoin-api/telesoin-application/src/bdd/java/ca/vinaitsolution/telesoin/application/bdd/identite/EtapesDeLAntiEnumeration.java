package ca.vinaitsolution.telesoin.application.bdd.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.identite.CumulDesRolesDeDepart;
import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUnAdministrateurDEtablissement;
import ca.vinaitsolution.telesoin.application.identite.PlafondDesLicences;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.identite.ReglesDesComptes;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantIndisponible;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Anti-énumération entre établissements à la création d'un compte » (US-648, CE-01 à CE-05). */
public class EtapesDeLAntiEnumeration {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final IdentifiantEtablissement BAS_SAINT_LAURENT = new IdentifiantEtablissement("SQ-BSL");
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong648!";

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
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final List<Throwable> refus = new ArrayList<>();
    private GererLesComptes gererLesComptes;

    @Etantdonné("un compte {string} en Abitibi-Témiscamingue et un compte {string} à la Capitale-Nationale")
    public void deuxComptes(String abitibi, String capitale) {
        gererLesComptes = new GererLesComptes(comptes, EMPREINTES,
                new ReglesDesComptes(new PolitiqueDesMotsDePasse(new ParametresDEssai().lecture(), EMPREINTES),
                        new PlafondDesLicences(new ContratsEnMemoire(), new ContratsEnMemoire()),
                        new CumulDesRolesDeDepart(new ChargementDesRoles(List.of(), new RolesEnMemoire(),
                                UUID::randomUUID, HORLOGE), new IncompatibilitesEnMemoire())),
                HORLOGE);
        comptes.enregistrer(compte(abitibi, ABITIBI));
        comptes.enregistrer(compte(capitale, CAPITALE));
        etablissements.enregistrer(Etablissement.inscrire(BAS_SAINT_LAURENT, "Bas-Saint-Laurent", "essai",
                MAINTENANT));
    }

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement,
                "Personne essayée", EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTES.calculer(MOT_DE_PASSE), false),
                MAINTENANT);
    }

    @Quand("l'administration de la Capitale-Nationale demande l'identifiant {string}")
    public void demande(String identifiant) {
        ContexteAutorisation administration = new ContexteAutorisation("admin.capitale", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
        retenir(catchThrowable(() -> gererLesComptes.creer(administration, new GererLesComptes.Creation(identifiant,
                "Personne demandée", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE))));
    }

    @Quand("l'exploitation ouvre un administrateur {string} pour le Bas-Saint-Laurent")
    public void exploitation(String identifiant) {
        OuvrirUnAdministrateurDEtablissement ouvrir = new OuvrirUnAdministrateurDEtablissement(etablissements,
                comptes, new PolitiqueDesMotsDePasse(new ParametresDEssai().lecture(), EMPREINTES), HORLOGE);
        ContexteAutorisation exploitant = new ContexteAutorisation("exploitation", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_SUPER_ADMIN));
        retenir(catchThrowable(() -> ouvrir.executer(exploitant, BAS_SAINT_LAURENT.code(),
                new OuvrirUnAdministrateurDEtablissement.Ouverture(identifiant, "Administration", MOT_DE_PASSE))));
    }

    private void retenir(Throwable refuse) {
        if (refuse != null) {
            refus.add(refuse);
        }
    }

    @Alors("la demande est refusée par {string}, sans citer {string}")
    public void refusee(String extrait, String valeur) {
        assertThat(refus).hasSize(1);
        assertThat(refus.getFirst()).isInstanceOf(IdentifiantIndisponible.class).hasMessageContaining(extrait);
        assertThat(refus.getFirst().getMessage().toLowerCase()).doesNotContain(valeur.toLowerCase());
    }

    @Alors("les deux refus sont identiques")
    public void identiques() {
        assertThat(refus).hasSize(2).allSatisfy(r -> assertThat(r).isInstanceOf(IdentifiantIndisponible.class));
        assertThat(refus.get(1).getMessage()).isEqualTo(refus.getFirst().getMessage());
        assertThat(((IdentifiantIndisponible) refus.get(1)).motif())
                .isEqualTo(((IdentifiantIndisponible) refus.getFirst()).motif());
    }

    @Alors("le compte {string} demeure en Abitibi-Témiscamingue")
    public void demeure(String identifiant) {
        assertThat(comptes.parIdentifiantDeConnexion(identifiant).orElseThrow().etablissement()).isEqualTo(ABITIBI);
    }

    @Alors("le compte {string} est ouvert à la Capitale-Nationale")
    public void ouvert(String identifiant) {
        assertThat(refus).isEmpty();
        assertThat(comptes.parIdentifiantDeConnexion(identifiant).orElseThrow().etablissement()).isEqualTo(CAPITALE);
    }
}
