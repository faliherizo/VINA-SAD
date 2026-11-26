package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IndexPatientSimule;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.InterrogerLIndexPatient;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Étapes de « Interrogation de l'index patient à l'inscription » (US-466, CE-01 à CE-08), index simulé (ADR-0111). */
public class EtapesDeLInterrogationDeLIndex {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final IdentifiantValeur IPM = new IdentifiantValeur(UUID.randomUUID());
    private static final String NAM = "TREL48531216";

    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final IndexPatientSimule index = new IndexPatientSimule();
    private InterrogerLIndexPatient interroger;
    private InterrogerLIndexPatient.VueReponse reponse;
    private RuntimeException refus;

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("agent", ICI, Set.of(), EnumSet.of(role));
    }

    @Etantdonné("l'index patient simulé, qui connaît {string} et {string} Tremblay")
    public void index(String premiere, String seconde) {
        index.personnes.put("IPM-1", "PID|1||IPM-1^^^IPM^PI~" + NAM + "^^^RAMQ^JHN||Tremblay^" + premiere
                + "||19480312||||||418-555-0100\r");
        index.personnes.put("IPM-2", "PID|2||IPM-2^^^IPM^PI||Tremblay^" + seconde + "||19500101\r");
        ValeurDeReferentiel systeme = new ValeurDeReferentiel(IPM, ICI, "systeme-source", "IPM",
                Libelles.francais("Index patient"), 1, true, null, new TreeMap<>(), null);
        interroger = new InterrogerLIndexPatient(new InterrogerLIndexPatient.Sorties(index, journal,
                new InterfacesEnMemoire.Chiffrement(), UUID::randomUUID), new InterrogerLIndexPatient.Registres(usagers,
                fiches, etablissement -> List.of(systeme), new ContinuiteEnMemoire.Transaction()),
                etablissement -> FUSEAU, Clock.fixed(MAINTENANT, FUSEAU));
    }

    @Etantdonné("Louise est au registre avec un autre téléphone")
    public void autreTelephone() {
        inscrire("581-555-0199");
    }

    @Etantdonné("Louise est au registre à l'identique")
    public void identique() {
        inscrire("418-555-0100");
    }

    @Etantdonné("l'index ne trouve personne")
    public void personne() {
        index.personnes.clear();
    }

    @Etantdonné("l'index refuse avec {string}")
    public void refuse(String motif) {
        index.refus = motif;
    }

    @Etantdonné("l'index ne répond pas")
    public void muet() {
        index.muet = true;
    }

    @Quand("l'agent cherche {string} {string} à l'index")
    public void cherche(String nom, String prenom) {
        chercher(Role.ROLE_TS_INSCRIPTION, nom, prenom);
    }

    @Quand("un intervenant cherche {string} {string} à l'index")
    public void intervenantCherche(String nom, String prenom) {
        chercher(Role.ROLE_TS_INTERVENANT, nom, prenom);
    }

    @Quand("l'agent retient la réponse {string}")
    public void retient(String identifiant) {
        tenter(() -> interroger.retenir(en(Role.ROLE_TS_INSCRIPTION), identifiant));
    }

    @Alors("{int} réponse lui est proposée")
    public void reponses(int nombre) {
        assertThat(reponse.personnes()).hasSize(nombre);
    }

    @Alors("{int} réponses lui sont proposées, la première {string}")
    public void reponses(int nombre, String issue) {
        assertThat(reponse.personnes()).hasSize(nombre);
        assertThat(reponse.personnes().getFirst().issue().name()).isEqualTo(issue);
        assertThat(reponse.personnes().getLast().issue()).isEqualTo(InterrogerLIndexPatient.Issue.INCOMPLET);
    }

    @Alors("le registre compte {int} fiche(s)")
    public void fiches(int nombre) {
        assertThat(usagers.contenu).hasSize(nombre);
    }

    @Alors("la fiche de Louise porte l'identifiant {string} de l'index")
    public void porte(String identifiant) {
        assertThat(fiches.porteurDeLIdentifiant(en(Role.ROLE_TS_INSCRIPTION), new IdentifiantSource(IPM, identifiant)))
                .contains(usagers.contenu.getFirst().identifiant());
    }

    @Alors("l'interrogation est consignée {string}")
    public void consignee(String statut) {
        assertThat(journal.messages.values()).singleElement().satisfies(message -> {
            assertThat(message.statut().name()).isEqualTo(statut);
            assertThat(message.dernier().description()).doesNotContain("Tremblay");
        });
    }

    @Alors("aucune interrogation n'est consignée")
    public void rienDeConsigne() {
        assertThat(journal.messages).isEmpty();
    }

    @Alors("côté index, le geste est refusé et dit {string}")
    public void refuseEtDit(String extrait) {
        assertThat(refus).hasMessageContaining(extrait);
    }

    private void chercher(Role role, String nom, String prenom) {
        tenter(() -> reponse = interroger.chercher(en(role), new InterrogerLIndexPatient.Recherche(null, nom, prenom,
                null)));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    private void inscrire(String telephone) {
        usagers.enregistrer(Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(NAM), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), telephone, "louise@exemple.ca"), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent"));
    }
}
