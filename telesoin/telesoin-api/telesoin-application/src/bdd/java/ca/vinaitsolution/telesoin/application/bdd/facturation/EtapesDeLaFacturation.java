package ca.vinaitsolution.telesoin.application.bdd.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.FormatsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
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

/** Étapes de « Rapprochement des factures des prestataires » (US-422, CE-01 à CE-05), sur doubles en mémoire. */
public class EtapesDeLaFacturation {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private final Map<UUID, FactureDePrestataire> factures = new LinkedHashMap<>();
    private final List<Tarif> tarifs = new ArrayList<>();
    private final List<FaitsDuPrestataire.Realise> realises = new ArrayList<>();
    private final List<FaitsDuPrestataire.Autorisation> mandats = new ArrayList<>();
    private final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    private final UUID eesad = UUID.randomUUID();
    private RapprocherLesFactures.VueFacture facture;
    private RuntimeException refus;
    private final RapprocherLesFactures rapprocher = new RapprocherLesFactures(new RapprocherLesFactures.Registres(
            new DepotFactures() {
                @Override
                public void enregistrer(FactureDePrestataire nouvelle) {
                    factures.put(nouvelle.identifiant(), nouvelle);
                }

                @Override
                public void decider(FactureDePrestataire decidee) {
                    factures.put(decidee.identifiant(), decidee);
                }

                @Override
                public Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID id) {
                    return Optional.ofNullable(factures.get(id));
                }

                @Override
                public List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> qui, int n) {
                    return List.copyOf(factures.values());
                }
            }, new DepotTarifs() {
                @Override
                public void ajouter(Tarif tarif) {
                    tarifs.add(tarif);
                }

                @Override
                public List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
                    return List.copyOf(tarifs);
                }
            }, (contexte, partenaire, du, au, nams) -> new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE),
            Map.of("AIDE", AIDE), List.of(new FaitsDuPrestataire.Couverture(AIDE, LocalDate.of(2027, 1, 1),
            Optional.empty())), List.copyOf(tarifs), List.copyOf(mandats), List.copyOf(realises), Set.of()),
            partenaires, new FormatsEnMemoire()), etablissement -> TORONTO, Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);

    @Etantdonné("l'EÉSAD avec un tarif de {int} dollars l'heure pour l'aide à domicile")
    public void eesad(int dollars) {
        Coordonnees coordonnees = new Coordonnees("12, rue de la Mer", "418-555-0101", "aide@eesad.ca");
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD de la Côte",
                new IdentifiantValeur(UUID.randomUUID()), coordonnees, Set.of("gaspe"), Set.of(AIDE), Optional.empty(),
                List.of(new Responsable("Julie Cyr", "Directrice", coordonnees)), StatutDuPartenaire.ACTIF, null),
                "pil", MAINTENANT));
        UUID entente = UUID.randomUUID();
        partenaires.inscrireUneEntente(new EntenteDePartenariat(entente, eesad, ICI, "E-2027", Set.of(AIDE),
                LocalDate.of(2027, 1, 1), Optional.empty(), "pil", MAINTENANT));
        rapprocher.ajouterUnTarif(PILOTE, eesad, new RapprocherLesFactures.CommandeTarif(entente, AIDE.valeur(),
                UniteDeTarif.HEURE, dollars * 100L, LocalDate.of(2027, 1, 1), null));
    }

    @Etantdonné("un mandat de l'EÉSAD pour Louise, et 1 h 30 d'aide réalisée chez elle le {string}")
    public void mandatEtRealise(String jour) {
        mandats.add(new FaitsDuPrestataire.Autorisation(LOUISE, AIDE, LocalDate.of(2027, 2, 1).atStartOfDay(TORONTO)
                .toInstant(), Optional.empty()));
        realises.add(new FaitsDuPrestataire.Realise(LOUISE, AIDE, LocalDate.parse(jour), Duration.ofMinutes(90),
                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
    }

    @Etantdonné("le pilote a importé la ligne {string}, {double} h pour {string} dollars")
    @Quand("le pilote importe la ligne {string}, {double} h pour {string} dollars")
    public void importer(String jour, double heures, String montant) {
        facture = rapprocher.importer(PILOTE, new RapprocherLesFactures.Reception(eesad, "F-1",
                LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), ("nam;date;service;quantite;montant\n"
                + "TREL48531216;" + jour + ";AIDE;" + heures + ";" + montant + "\n").getBytes(StandardCharsets.UTF_8)));
    }

    @Quand("le pilote approuve la facture sans motif")
    public void approuverSansMotif() {
        try {
            rapprocher.decider(PILOTE, UUID.fromString(facture.identifiant()), FactureDePrestataire.Issue.APPROUVEE, "");
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Quand("le pilote conteste la facture pour {string}")
    public void contester(String motif) {
        facture = rapprocher.decider(PILOTE, UUID.fromString(facture.identifiant()), FactureDePrestataire.Issue.CONTESTEE,
                motif);
    }

    @Alors("la ligne concorde, au montant attendu de {long} cents")
    public void concorde(long attendu) {
        assertThat(facture.detail()).singleElement().satisfies(ligne -> {
            assertThat(ligne.ecarts()).isEmpty();
            assertThat(ligne.montantAttenduEnCents()).isEqualTo(attendu);
        });
    }

    @Alors("la ligne est en écart {string}")
    public void ecart(String ecart) {
        assertThat(facture.detail()).singleElement().satisfies(ligne -> assertThat(ligne.ecarts()).contains(ecart));
    }

    @Alors("côté facturation, le geste est refusé par la règle {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("la facture est {string} avec le motif {string}")
    public void decidee(String issue, String motif) {
        assertThat(facture.decision()).isEqualTo(issue);
        assertThat(facture.motif()).isEqualTo(motif);
    }
}
