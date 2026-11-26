package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IndexPatientSimule;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** L'index patient interrogé à l'inscription (19.9, ADR-0111) : ce que les scénarios US-466 ne disent pas. */
@DisplayName("Interroger l'index patient (ADR-0111)")
class InterrogerLIndexPatientTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final IdentifiantValeur IPM = new IdentifiantValeur(UUID.randomUUID());
    private static final String NAM = "TREL48531216";
    private static final ContexteAutorisation AGENT = new ContexteAutorisation("agent", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INSCRIPTION));

    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final IndexPatientSimule index = new IndexPatientSimule();
    private final List<ValeurDeReferentiel> systemes = new ArrayList<>();
    private InterrogerLIndexPatient interroger;

    private static ValeurDeReferentiel systeme(boolean active, String code, String externe) {
        return new ValeurDeReferentiel(IPM, ICI, "systeme-source", code, Libelles.francais("Index"), 1, active, null,
                new TreeMap<>(), externe);
    }

    @BeforeEach
    void preparer() {
        systemes.add(systeme(true, "INDEX", "IPM"));
        index.personnes.put("IPM-1", "PID|1||IPM-1^^^IPM^PI~" + NAM
                + "^^^RAMQ^JHN||Tremblay^Louise||19480312||||||418-555-0100\r");
        interroger = new InterrogerLIndexPatient(new InterrogerLIndexPatient.Sorties(index, journal,
                new InterfacesEnMemoire.Chiffrement(), UUID::randomUUID), new InterrogerLIndexPatient.Registres(usagers,
                fiches, etablissement -> systemes, new ContinuiteEnMemoire.Transaction()), etablissement -> FUSEAU,
                Clock.fixed(MAINTENANT, FUSEAU));
    }

    private Usager inscrire(String prenom, String telephone) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(NAM), "Tremblay", prenom,
                LocalDate.of(1948, 3, 12), telephone, "l@exemple.ca"), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "a");
        usagers.enregistrer(usager);
        return usager;
    }

    private InterrogerLIndexPatient.VueReponse chercher() {
        return interroger.chercher(AGENT, new InterrogerLIndexPatient.Recherche(NAM, null, null,
                LocalDate.of(1948, 3, 12)));
    }

    @Test
    @DisplayName("la recherche par NAM nomme l'autorité; l'écart est donné champ par champ, hors courriel")
    void ecarts() {
        inscrire("Louise-Anne", "418-555-0100");
        InterrogerLIndexPatient.VuePersonne personne = chercher().personnes().getFirst();
        assertThat(personne.issue()).isEqualTo(InterrogerLIndexPatient.Issue.DIVERGENT);
        assertThat(personne.ecarts()).singleElement().satisfies(ecart -> assertThat(ecart.champ()).isEqualTo("prenom"));
        assertThat(personne.identifiant()).isEqualTo("IPM-1");
        assertThat(index.recus.getFirst().exiger("QPD").repetitions(3)).containsExactly("@PID.3.1^" + NAM,
                "@PID.3.4^RAMQ", "@PID.3.5^JHN", "@PID.7.1^19480312");
    }

    @Test
    @DisplayName("un téléphone que l'index ne dit pas n'est pas un écart; sans NAM ni identifiant, rien à retenir")
    void sansTelephone() {
        index.personnes.put("IPM-1", "PID|1||IPM-1^^^IPM^PI~" + NAM + "^^^RAMQ^JHN||Tremblay^Louise||19480312\r");
        index.personnes.put("X", "PID|2||" + NAM + "^^^RAMQ^JHN||Tremblay^Louise||19480312\r");
        inscrire("Louise", "418-555-0100");
        InterrogerLIndexPatient.VueReponse reponse = interroger.chercher(AGENT,
                new InterrogerLIndexPatient.Recherche(" ", "Tremblay", "Louise", null));
        assertThat(reponse.personnes()).extracting(InterrogerLIndexPatient.VuePersonne::issue).containsExactly(
                InterrogerLIndexPatient.Issue.IDENTIQUE, InterrogerLIndexPatient.Issue.INCOMPLET);
        assertThat(reponse.limiteAtteinte()).isFalse();
        assertThat(interroger.retenir(AGENT, "IPM-1").creee()).isFalse();
    }

    @Test
    @DisplayName("un identifiant de l'index porté par une autre fiche est un doublon à examiner")
    void conflit() {
        Usager autre = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("GAGP48531216"), "Gagnon",
                "Paul", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "a");
        usagers.enregistrer(autre);
        new IdentifiantDeLIndex(systemes.getFirst(), "IPM-1", "a", MAINTENANT).porter(fiches, AGENT,
                autre.identifiant());
        assertThatThrownBy(() -> interroger.retenir(AGENT, "IPM-1")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("doublon");
        assertThat(usagers.contenu).hasSize(1);
        assertThat(fiches.porteurDeLIdentifiant(AGENT, new IdentifiantSource(IPM, "IPM-1")))
                .contains(autre.identifiant());
    }

    @Test
    @DisplayName("la personne retenue est relue de l'index : disparue ou incomplète, elle ne s'inscrit pas")
    void relue() {
        assertThatThrownBy(() -> interroger.retenir(AGENT, "INCONNU")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne connaît plus");
        index.personnes.put("IPM-2", "PID|1||IPM-2^^^IPM^PI||Tremblay^Lucie\r");
        assertThatThrownBy(() -> interroger.retenir(AGENT, "IPM-2")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("incomplète");
        assertThat(index.recus.getLast().exiger("QPD").repetitions(3)).containsExactly("@PID.3.1^IPM-2",
                "@PID.3.4^IPM");
    }

    @Test
    @DisplayName("sans système IPM actif, l'interrogation le dit; sans droit, rien n'est émis")
    void refus() {
        systemes.clear();
        systemes.add(systeme(false, "IPM", null));
        assertThatThrownBy(() -> interroger.retenir(AGENT, "IPM-1")).isInstanceOf(IndexPatientIndisponible.class)
                .hasMessageContaining("IPM");
        systemes.add(systeme(true, "IPM", " "));
        assertThat(interroger.retenir(AGENT, "IPM-1").creee()).isTrue();
        assertThatThrownBy(() -> interroger.retenir(new ContexteAutorisation("i", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), "IPM-1")).isInstanceOf(AccesRefuse.class);
        systemes.clear();
        systemes.add(systeme(true, "IPM", null));
        assertThat(chercher().personnes()).hasSize(1);
    }

    @Test
    @DisplayName("une interrogation sans réponse se reprend telle quelle : elle dit si l'index répond de nouveau")
    void reprise() {
        index.muet = true;
        assertThatThrownBy(this::chercher).isInstanceOf(IndexPatientIndisponible.class)
                .hasMessageContaining("ne répond pas");
        MessageDInterface enErreur = journal.messages.values().iterator().next();
        assertThat(enErreur.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        index.muet = false;
        MessageDInterface repris = interroger.reprendre(enErreur, "pilote");
        assertThat(repris.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(journal.messages.get(enErreur.identifiant()).traitements()).hasSize(2);
        assertThat(usagers.contenu).isEmpty();
    }
}
