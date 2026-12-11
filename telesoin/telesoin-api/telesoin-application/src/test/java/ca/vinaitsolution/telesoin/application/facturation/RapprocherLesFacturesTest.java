package ca.vinaitsolution.telesoin.application.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.FormatsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tarifs, import, rapprochement et décision des factures de prestataires (critère 9.1, ADR-0067). */
@DisplayName("Rapprochement des factures de prestataires (ADR-0067)")
class RapprocherLesFacturesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 2);
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur REPAS = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT));

    private final Map<UUID, FactureDePrestataire> factures = new LinkedHashMap<>();
    private final List<Tarif> tarifs = new ArrayList<>();
    private final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    private UUID eesad;
    private UUID entente;
    private RapprocherLesFactures rapprocher;

    @BeforeEach
    void preparer() {
        eesad = UUID.randomUUID();
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD de la Côte",
                new IdentifiantValeur(UUID.randomUUID()), new Coordonnees("12, rue de la Mer", "418-555-0101",
                "aide@eesad.ca"), Set.of("gaspe"), Set.of(AIDE, REPAS), Optional.empty(), List.of(new Responsable("Julie Cyr",
                "Directrice", new Coordonnees("12, rue de la Mer", "418-555-0101", "aide@eesad.ca"))),
                StatutDuPartenaire.ACTIF, null), "pil", MAINTENANT));
        entente = UUID.randomUUID();
        partenaires.inscrireUneEntente(new EntenteDePartenariat(entente, eesad, ICI, "E-2027", Set.of(AIDE),
                JOUR.minusDays(60), Optional.empty(), "pil", MAINTENANT));
        DepotFactures depotFactures = new DepotFactures() {
            @Override
            public void enregistrer(FactureDePrestataire facture) {
                factures.put(facture.identifiant(), facture);
            }

            @Override
            public void decider(FactureDePrestataire decidee) {
                factures.put(decidee.identifiant(), decidee);
            }

            @Override
            public Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
                return Optional.ofNullable(factures.get(identifiant));
            }

            @Override
            public List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> partenaire,
                                                       int limite) {
                return factures.values().stream().filter(facture -> partenaire.map(facture.partenaire()::equals)
                        .orElse(true)).toList();
            }
        };
        DepotTarifs depotTarifs = new DepotTarifs() {
            @Override
            public void ajouter(Tarif tarif) {
                tarifs.add(tarif);
            }

            @Override
            public List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
                return List.copyOf(tarifs);
            }
        };
        rapprocher = new RapprocherLesFactures(new RapprocherLesFactures.Registres(depotFactures, depotTarifs,
                (contexte, partenaire, du, au, nams) -> new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE),
                        Map.of("AIDE", AIDE), List.of(new FaitsDuPrestataire.Couverture(AIDE, JOUR.minusDays(60),
                        Optional.empty())), List.copyOf(tarifs), List.of(new FaitsDuPrestataire.Autorisation(LOUISE,
                        AIDE, JOUR.minusDays(5).atStartOfDay(TORONTO).toInstant(), Optional.empty())),
                        List.of(new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR, Duration.ofMinutes(90),
                                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)), Set.of()),
                partenaires, new FormatsEnMemoire()), etablissement -> TORONTO, Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);
    }

    private RapprocherLesFactures.Reception reception(String lignes) {
        return new RapprocherLesFactures.Reception(eesad, "F-2027-03", JOUR.withDayOfMonth(1), JOUR.withDayOfMonth(31),
                ("nam;date;service;quantite;montant\n" + lignes).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("un tarif s'ajoute à une entente qui couvre le service; sinon il est refusé")
    void tarifs() {
        RapprocherLesFactures.VueTarif tarif = rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures
                .CommandeTarif(entente, AIDE.valeur(), UniteDeTarif.HEURE, 3_500, JOUR.minusDays(60), null));
        assertThat(tarif.prixEnCents()).isEqualTo(3_500);
        assertThat(tarif.au()).isNull();
        assertThat(rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures.CommandeTarif(entente,
                AIDE.valeur(), UniteDeTarif.HEURE, 3_600, JOUR.minusDays(60), JOUR.plusDays(60))).au())
                .isEqualTo(JOUR.plusDays(60).toString());
        assertThat(rapprocher.tarifs(PILOTE, eesad)).hasSize(2);
        assertThatThrownBy(() -> rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures.CommandeTarif(
                entente, REPAS.valeur(), UniteDeTarif.VISITE, 900, JOUR, null))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne couvre pas");
        assertThatThrownBy(() -> rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures.CommandeTarif(
                UUID.randomUUID(), AIDE.valeur(), UniteDeTarif.HEURE, 1, JOUR, null)))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("une facture importée est rapprochée ligne à ligne, puis approuvée ou contestée avec un motif")
    void importerEtDecider() {
        rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures.CommandeTarif(entente, AIDE.valeur(),
                UniteDeTarif.HEURE, 3_500, JOUR.minusDays(60), null));
        RapprocherLesFactures.VueFacture facture = rapprocher.importer(PILOTE, reception(
                "TREL48531216;2027-03-02;AIDE;1,5;52,50\nTREL48531216;2027-03-03;AIDE;2;70\n"));
        assertThat(facture.montantEnCents()).isEqualTo(12_250);
        assertThat(facture.lignesEnEcart()).isEqualTo(1);
        assertThat(facture.montantEnEcartEnCents()).isEqualTo(7_000);
        assertThat(facture.detail().getFirst().ecarts()).isEmpty();
        assertThat(facture.detail().getFirst().montantAttenduEnCents()).isEqualTo(5_250L);
        assertThat(facture.detail().get(1).ecarts()).containsExactly("NON_REALISE");
        assertThat(facture.detail().get(1).libellesDEcarts()).singleElement().asString().contains("Aucun service");
        UUID id = UUID.fromString(facture.identifiant());
        assertThat(rapprocher.factures(PILOTE, eesad)).singleElement()
                .satisfies(resume -> assertThat(resume.detail()).isEmpty());
        assertThat(rapprocher.factures(PILOTE, null)).hasSize(1);
        assertThat(rapprocher.facture(PILOTE, id).detail()).hasSize(2);
        assertThatThrownBy(() -> rapprocher.decider(PILOTE, id, FactureDePrestataire.Issue.APPROUVEE, " "))
                .isInstanceOf(RegleMetierViolee.class);
        RapprocherLesFactures.VueFacture contestee = rapprocher.decider(PILOTE, id,
                FactureDePrestataire.Issue.CONTESTEE, "Visite du 3 mars non réalisée");
        assertThat(contestee.decision()).isEqualTo("CONTESTEE");
        assertThat(contestee.motif()).isEqualTo("Visite du 3 mars non réalisée");
        assertThat(contestee.decideePar()).isEqualTo("pil.roy");
        assertThatThrownBy(() -> rapprocher.facture(PILOTE, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("une facture illisible, hors période, sans période ou d'un partenaire inconnu est refusée")
    void refus() {
        assertThatThrownBy(() -> rapprocher.importer(PILOTE, reception("TREL48531216;hier;AIDE;1;35\n")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne se lit pas").hasMessageContaining("Ligne 2");
        assertThatThrownBy(() -> rapprocher.importer(PILOTE, reception("TREL48531216;2027-04-02;AIDE;1;35\n")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ligne 2 est hors de la période");
        assertThatThrownBy(() -> rapprocher.importer(PILOTE, new RapprocherLesFactures.Reception(eesad, "F", null,
                JOUR, new byte[0]))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("période facturée");
        assertThatThrownBy(() -> rapprocher.importer(PILOTE, new RapprocherLesFactures.Reception(eesad, "F", JOUR,
                null, null))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> rapprocher.importer(PILOTE, new RapprocherLesFactures.Reception(UUID.randomUUID(),
                "F", JOUR, JOUR, new byte[0]))).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> rapprocher.factures(INTERVENANTE, null)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rapprocher.formatEnVigueur(INTERVENANTE, eesad)).isInstanceOf(AccesRefuse.class);
    }
}
