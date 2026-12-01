package ca.vinaitsolution.telesoin.domain.bdd.sante;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Médication en SAD » (US-561, CE-01 à CE-09). Identifiants et instants tirés de compteurs : le domaine
 * n'en tire aucun.
 */
public class EtapesDeLaMedicationEnSad {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(561, 1));
    private static final UUID METOPROLOL = new UUID(561, 2);
    private static final IdentifiantValeur ORALE = new IdentifiantValeur(new UUID(561, 3));
    private static final Instant MAINTENANT = Instant.parse("2026-12-01T18:00:00Z");
    private static final String DOSE = "1 comprimé de 50 mg";

    private final AtomicLong rang = new AtomicLong(1_000);
    private final Referentiel adhesions = Referentiel.semer(ObservationDeLaMedication.adhesions(), ICI,
            () -> new UUID(561, rang.incrementAndGet()), Optional.empty());
    private final List<AdministrationDeMedicament> administrations = new ArrayList<>();
    private AdministrationDeMedicament derniere;
    private AllergieOuIntolerance allergie;
    private RegleMetierViolee refus;
    private boolean suiviAccepte;

    @Etantdonné("une prise de Metoprolol prévue à {string}")
    public void prevue(String heure) {
        consigner(new AdministrationDeMedicament.Geste(IssueDAdministration.PREVUE, Optional.of(a(heure)),
                Optional.empty(), Optional.of(DOSE), ORALE, Optional.empty()), Optional.empty(), Optional.empty());
    }

    @Quand("la prise de {string} est consignée donnée")
    public void donnee(String heure) {
        consigner(donnee(a(heure)), Optional.of(prevueA(heure).identifiant()), Optional.empty());
    }

    @Quand("la prise de {string} est documentée de nouveau")
    public void deNouveau(String heure) {
        refus = refus(() -> historique().exigerRealisable(prevueA(heure).identifiant()));
    }

    @Quand("on consigne une prise de Metoprolol non donnée sans motif")
    public void nonDonneeSansMotif() {
        refus = refus(() -> new AdministrationDeMedicament.Geste(IssueDAdministration.NON_DONNEE, Optional.empty(),
                Optional.empty(), Optional.empty(), ORALE, Optional.empty()));
    }

    @Quand("on consigne une prise de Metoprolol donnée sans dose")
    public void donneeSansDose() {
        refus = refus(() -> new AdministrationDeMedicament.Geste(IssueDAdministration.DONNEE, Optional.empty(),
                Optional.of(a("08:00")), Optional.empty(), ORALE, Optional.empty()));
    }

    @Etantdonné("une prise de Metoprolol consignée donnée par erreur")
    public void donneeParErreur() {
        consigner(donnee(a("08:00")), Optional.empty(), Optional.empty());
    }

    @Quand("un addendum {string} la corrige en prise non donnée")
    public void addendum(String motif) {
        AdministrationDeMedicament corrigee = historique().exigerCorrigeable(derniere.identifiant());
        consigner(new AdministrationDeMedicament.Geste(IssueDAdministration.NON_DONNEE, Optional.empty(),
                Optional.empty(), Optional.empty(), ORALE, Optional.of(motif)), Optional.empty(),
                Optional.of(new AddendumDeCorrection(corrigee.identifiant(), "Consignée donnée par erreur")));
        derniere.exigerQuIlCorrige(corrigee);
    }

    @Quand("un second addendum vise la même prise donnée")
    public void secondAddendum() {
        refus = refus(() -> historique().exigerCorrigeable(parIssue(IssueDAdministration.DONNEE).identifiant()));
    }

    @Alors("la prise {word} de Metoprolol est {string}")
    public void etat(String issue, String etat) {
        assertThat(ligne(issue).etat()).isEqualTo(HistoriqueDesAdministrations.Etat.valueOf(etat));
    }

    @Alors("la prise non donnée de Metoprolol est {string}")
    public void etatNonDonnee(String etat) {
        etat("non-donnee", etat);
    }

    @Alors("l'administration est refusée : {string}")
    public void administrationRefusee(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).isEqualTo(message);
    }

    @Quand("on consigne le suivi avec l'adhésion {string} sans intervention")
    public void suiviSansIntervention(String adhesion) {
        observer(adhesion, null, null);
    }

    @Quand("on consigne le suivi avec l'adhésion {string} et l'intervention {string}")
    public void suiviAvecIntervention(String adhesion, String intervention) {
        observer(adhesion, null, intervention);
    }

    @Quand("on consigne le suivi avec l'adhésion {string} et l'effet {string} sans intervention")
    public void suiviAvecEffet(String adhesion, String effet) {
        observer(adhesion, effet, null);
    }

    @Alors("le suivi de la médication est refusé : {string}")
    public void suiviRefuse(String message) {
        administrationRefusee(message);
    }

    @Alors("le suivi de la médication est accepté")
    public void suiviAccepte() {
        assertThat(suiviAccepte).isTrue();
    }

    @Etantdonné("une allergie à {string} confirmée au volet allergique")
    public void allergieConnue(String substance) {
        IdentifiantValeur medicament = new IdentifiantValeur(new UUID(561, 50));
        TypeDeReferentiel criticites = TypeDeReferentiel.declarer(AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE,
                        "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(AllergieOuIntolerance.EXIGE_LA_REACTION, false))
                .valeurs(SemenceDeValeur.de("LEGERE", "Légère"));
        ValeurDeReferentiel legere = Referentiel.semer(criticites, ICI, () -> new UUID(561, rang.incrementAndGet()),
                Optional.empty()).parCode("LEGERE").orElseThrow();
        allergie = AllergieOuIntolerance.consigner(new AllergieOuIntolerance.Declaration(RITA, ICI, substance,
                medicament, legere.id(), null), legere, "inf.annie", MAINTENANT);
    }

    @Alors("une réaction observée à {string} désigne cette allergie")
    public void designe(String substance) {
        assertThat(allergie.designeLaMemeSubstance(substance)).isTrue();
    }

    @Alors("une réaction observée à {string} n'y correspond pas")
    public void neDesignePas(String substance) {
        assertThat(allergie.designeLaMemeSubstance(substance)).isFalse();
    }

    @Alors("aucun champ d'une administration ne porte de validation, de préparation ni de distribution")
    public void horsDuCircuit() {
        for (Class<?> type : List.of(AdministrationDeMedicament.class, AdministrationDeMedicament.Visee.class,
                AdministrationDeMedicament.Geste.class, AdministrationDeMedicament.Consignation.class)) {
            assertThat(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName)
                    .map(String::toLowerCase))
                    .noneMatch(nom -> nom.contains("valid") || nom.contains("prepar") || nom.contains("distribu"));
        }
    }

    private void observer(String adhesion, String effet, String intervention) {
        ValeurDeReferentiel lue = adhesions.parCode(adhesion).orElseThrow();
        suiviAccepte = false;
        refus = refus(() -> {
            new ObservationDeLaMedication(new UUID(561, rang.incrementAndGet()),
                    new ObservationDeLaMedication.Sujet(RITA, ICI, Optional.of(METOPROLOL)),
                    new ObservationDeLaMedication.Constat(a("08:30"), lue.id(), Optional.ofNullable(effet),
                            Optional.empty(), Optional.ofNullable(intervention)),
                    ObservationDeLaMedication.Suites.AUCUNE,
                    new ObservationDeLaMedication.Consignation("inf.annie", MAINTENANT), Optional.empty())
                    .exigerUneInterventionSiEcart(lue);
            suiviAccepte = true;
        });
    }

    private static AdministrationDeMedicament.Geste donnee(Instant heure) {
        return new AdministrationDeMedicament.Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.of(heure),
                Optional.of(DOSE), ORALE, Optional.empty());
    }

    private void consigner(AdministrationDeMedicament.Geste geste, Optional<UUID> realise,
                           Optional<AddendumDeCorrection> addendum) {
        derniere = new AdministrationDeMedicament(new UUID(561, rang.incrementAndGet()),
                new AdministrationDeMedicament.Visee(RITA, ICI, METOPROLOL), geste,
                new AdministrationDeMedicament.Consignation("inf.annie", MAINTENANT), realise, addendum);
        realise.ifPresent(prevue -> derniere.exigerQuElleRealise(historique().exigerRealisable(prevue)));
        administrations.add(derniere);
    }

    private AdministrationDeMedicament prevueA(String heure) {
        return administrations.stream().filter(administration -> administration.geste().prevueA()
                .equals(Optional.of(a(heure)))).findFirst().orElseThrow();
    }

    private AdministrationDeMedicament parIssue(IssueDAdministration issue) {
        return administrations.stream().filter(administration -> administration.geste().issue() == issue)
                .findFirst().orElseThrow();
    }

    private HistoriqueDesAdministrations.Ligne ligne(String issue) {
        IssueDAdministration attendue = switch (issue) {
            case "prévue" -> IssueDAdministration.PREVUE;
            case "donnée" -> IssueDAdministration.DONNEE;
            default -> IssueDAdministration.NON_DONNEE;
        };
        UUID identifiant = parIssue(attendue).identifiant();
        return historique().lignes().stream().filter(ligne -> ligne.administration().identifiant().equals(identifiant))
                .findFirst().orElseThrow();
    }

    private HistoriqueDesAdministrations historique() {
        return HistoriqueDesAdministrations.de(administrations);
    }

    private static Instant a(String heure) {
        return Instant.parse("2026-12-01T" + heure + ":00Z");
    }

    private static RegleMetierViolee refus(Runnable geste) {
        try {
            geste.run();
            return null;
        } catch (RegleMetierViolee refusee) {
            return refusee;
        }
    }
}
