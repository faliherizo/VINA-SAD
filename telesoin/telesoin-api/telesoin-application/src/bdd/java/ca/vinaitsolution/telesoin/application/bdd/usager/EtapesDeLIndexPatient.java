package ca.vinaitsolution.telesoin.application.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.SynchroniserAvecLIndexPatient;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Étapes de « Index patient maître et doublons d'usagers » (US-402, CE-01 à CE-06), sur doubles en mémoire. */
public class EtapesDeLIndexPatient {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantValeur IPM = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation SYSTEME = ContexteAutorisation.systeme(ICI);
    private static final ContexteAutorisation COMMIS = new ContexteAutorisation("commis", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INSCRIPTION));

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Historique historique = new FicheUsagerEnMemoire.Historique();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers, historique);
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final SynchroniserAvecLIndexPatient synchroniser = new SynchroniserAvecLIndexPatient(
            new SynchroniserAvecLIndexPatient.Registres(usagers, fiches, historique, doublons),
            etablissement -> List.of(new ValeurDeReferentiel(IPM, ICI, "systeme-source", "IPM",
                    Libelles.francais("Index patient maître"), 1, true, null, new TreeMap<>(), null)),
            UUID::randomUUID);
    private final GererLesDoublonsDUsagers gerer = new GererLesDoublonsDUsagers(doublons, usagers,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC),
            ca.vinaitsolution.telesoin.application.doubles.CompteEtFusionEnMemoire.sansConsequence());
    private IdentifiantUsager louise;
    private RuntimeException refus;

    private void envoyer(String evenement, String segments) {
        synchroniser.traiter(SYSTEME, new TraitementDeMessage.Recu(UUID.randomUUID(), new FluxHl7("ipm", ICI,
                Set.of("IPM"), SynchroniserAvecLIndexPatient.CODE), MessageHl7.analyser(
                "MSH|^~\\&|IPM|RSS|TELESOIN|CN|20270301100000||ADT^" + evenement + "|M-" + UUID.randomUUID()
                        + "|P|2.5\r" + segments), MAINTENANT));
    }

    private static String pid(String ipm, String nam, String nom) {
        return "PID|1||" + ipm + "^^^IPM" + (nam == null ? "" : "~" + nam + "^^^RAMQ^JHN") + "||" + nom
                + "^Louise||19480312\r";
    }

    private IdentifiantUsager porteur(String ipm) {
        return fiches.porteurDeLIdentifiant(SYSTEME, new IdentifiantSource(IPM, ipm)).orElseThrow();
    }

    @Etantdonné("l'index a envoyé {string} pour {string}, NAM {string}, nom {string}")
    @Quand("l'index envoie {string} pour {string}, NAM {string}, nom {string}")
    public void index(String evenement, String ipm, String nam, String nom) {
        envoyer(evenement, pid(ipm, nam, nom));
    }

    @Etantdonné("le dossier de Louise inscrit à la main, NAM {string}")
    public void inscrite(String nam) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), "Tremblay", "Louise",
                LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "commis");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    @Etantdonné("deux dossiers de l'index, {string} et {string}")
    public void deuxDossiers(String premier, String second) {
        envoyer("A28", pid(premier, "TREL48531216", "Tremblay"));
        envoyer("A28", pid(second, "GAGP48531216", "Gagnon"));
    }

    @Etantdonné("l'index a annoncé la fusion de {string} dans {string}")
    @Quand("l'index annonce la fusion de {string} dans {string}")
    public void fusion(String verse, String conserve) {
        envoyer("A40", pid(conserve, null, "Tremblay") + "MRG|" + verse + "^^^IPM\r");
    }

    @Quand("la personne à l'inscription fusionne le doublon pour {string}")
    public void fusionner(String motif) {
        gerer.fusionner(COMMIS, doublons.doublons.keySet().iterator().next(), motif);
    }

    @Quand("la personne à l'inscription annule la fusion pour {string}")
    public void annuler(String motif) {
        gerer.annuler(COMMIS, doublons.doublons.keySet().iterator().next(), motif);
    }

    @Quand("la personne à l'inscription écarte le doublon sans motif")
    public void ecarterSansMotif() {
        try {
            gerer.ecarter(COMMIS, doublons.doublons.keySet().iterator().next(), " ");
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("un dossier « Tremblay, Louise » venu de l'index porte {string}")
    public void cree(String ipm) {
        Usager usager = usagers.parIdentifiant(SYSTEME, porteur(ipm)).orElseThrow();
        assertThat(usager.nomAffichage()).isEqualTo("Tremblay, Louise");
        assertThat(usager.source()).isEqualTo(SourceUsager.INDEX_PATIENT);
    }

    @Alors("le dossier de Louise porte {string}")
    public void porte(String ipm) {
        assertThat(porteur(ipm)).isEqualTo(louise);
    }

    @Alors("l'établissement compte {int} dossier")
    public void compte(int nombre) {
        assertThat(usagers.contenu).hasSize(nombre);
    }

    @Alors("le dossier porté par {string} se nomme « {word}, Louise »")
    public void nom(String ipm, String nom) {
        assertThat(usagers.parIdentifiant(SYSTEME, porteur(ipm)).orElseThrow().nom()).isEqualTo(nom);
    }

    @Alors("l'historique de la fiche garde le changement de nom")
    public void historique() {
        assertThat(historique.modifications).anySatisfy(modification -> assertThat(modification.changements())
                .anyMatch(changement -> ChangementDeChamp.NOM.equals(changement.champ())));
    }

    @Alors("un doublon « Fusion reçue de l'index patient \\(A40) » attend une décision")
    public void doublonPropose() {
        assertThat(gerer.doublons(COMMIS, true)).singleElement()
                .satisfies(vue -> assertThat(vue.origine()).isEqualTo("FUSION_A40"));
    }

    @Alors("le doublon est « Fusion annulée » avec {int} décisions motivées")
    public void annule(int nombre) {
        GererLesDoublonsDUsagers.VueDoublon vue = gerer.doublons(COMMIS, false).getFirst();
        assertThat(vue.libelleEtat()).isEqualTo("Fusion annulée");
        assertThat(vue.decisions()).hasSize(nombre).allMatch(decision -> !decision.motif().isBlank());
    }

    @Alors("côté doublons, le geste est refusé par la règle {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }
}
