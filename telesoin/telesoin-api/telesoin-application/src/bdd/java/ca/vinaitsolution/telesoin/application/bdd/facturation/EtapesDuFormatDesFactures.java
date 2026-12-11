package ca.vinaitsolution.telesoin.application.bdd.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.FormatsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture;
import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.application.facturation.SaisieDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.ChampDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.EncodageDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FichierDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDeChamps;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDeMilliers;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDecimal;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeMontant;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteFacturee;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Format d'import des factures » (US-463, CE-01 à CE-08), sur doubles en mémoire. */
public class EtapesDuFormatDesFactures {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final LocalDate DEBUT = LocalDate.of(2027, 1, 1);
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private final List<FactureDePrestataire> factures = new ArrayList<>();
    private final List<FaitsDuPrestataire.Realise> realises = new ArrayList<>();
    private final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    private final FormatsEnMemoire formats = new FormatsEnMemoire();
    private final UUID eesad = UUID.randomUUID();
    private long tarifEnCents;
    private UUID version;
    private RapprocherLesFactures.VueFacture facture;
    private GererLesFormatsDeFacture.VueEssai essai;
    private RuntimeException refus;

    private final GererLesFormatsDeFacture gerer = new GererLesFormatsDeFacture(
            new GererLesFormatsDeFacture.Registres(formats, partenaires, contexte -> Set.of("AIDE")),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);
    private final RapprocherLesFactures rapprocher = new RapprocherLesFactures(new RapprocherLesFactures.Registres(
            new FacturesEnMemoire(), new AucunTarif(), (contexte, partenaire, du, au, nams) -> faits(), partenaires,
            formats), etablissement -> TORONTO, Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);

    private FaitsDuPrestataire faits() {
        return new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE), Map.of("AIDE", AIDE),
                List.of(new FaitsDuPrestataire.Couverture(AIDE, DEBUT, Optional.empty())),
                List.of(new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), AIDE, UniteDeTarif.HEURE, tarifEnCents,
                        DEBUT, Optional.empty(), "pil", MAINTENANT)),
                List.of(new FaitsDuPrestataire.Autorisation(LOUISE, AIDE, DEBUT.atStartOfDay(TORONTO).toInstant(),
                        Optional.empty())), realises, Set.of());
    }

    @Etantdonné("une EÉSAD prête à facturer, 1 h 30 d'aide réalisée le {string} à {int} dollars l'heure")
    public void preparer(String jour, int dollars) {
        Coordonnees coordonnees = new Coordonnees("12, rue de la Mer", "418-555-0101", "aide@eesad.ca");
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD de la Côte",
                new IdentifiantValeur(UUID.randomUUID()), coordonnees, Set.of("gaspe"), Set.of(AIDE), Optional.empty(),
                List.of(new Responsable("Julie Cyr", "Directrice", coordonnees)), StatutDuPartenaire.ACTIF, null),
                "pil", MAINTENANT));
        tarifEnCents = dollars * 100L;
        realises.add(new FaitsDuPrestataire.Realise(LOUISE, AIDE, LocalDate.parse(jour), Duration.ofMinutes(90),
                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
    }

    @Etantdonné("la version 1 du format « Minutes » pour l'EÉSAD")
    public void decrire() {
        version = UUID.fromString(gerer.enregistrer(PILOTE, new GererLesFormatsDeFacture.CommandeFormat(eesad,
                "Minutes", minutes())).identifiant());
    }

    @Etantdonné("la version 1 du format « Minutes » pour l'EÉSAD, essayée et en vigueur")
    public void decrireEtActiver() {
        decrire();
        essayer("TREL48531216|02/03/2027|A1|90|5250|E-77");
        activer();
    }

    private SaisieDeFormat minutes() {
        List<SaisieDeFormat.Colonne> colonnes = new ArrayList<>();
        for (ChampDeFacture champ : List.of(ChampDeFacture.NAM, ChampDeFacture.DATE, ChampDeFacture.SERVICE,
                ChampDeFacture.QUANTITE, ChampDeFacture.MONTANT, ChampDeFacture.PRESTATAIRE)) {
            colonnes.add(new SaisieDeFormat.Colonne(champ, null, colonnes.size() + 1));
        }
        return new SaisieDeFormat(EncodageDeFacture.UTF_8, SeparateurDeChamps.BARRE_VERTICALE, false, false, 0, 0, "",
                colonnes, "JJ/MM/AAAA", SeparateurDecimal.POINT, SeparateurDeMilliers.AUCUN, false,
                UniteDeMontant.CENTS, UniteFacturee.MINUTE, Map.of(), Map.of("A1", "AIDE"), Map.of("E-77", eesad));
    }

    @Quand("le pilote essaie la version 1 sur {string}")
    public void essayer(String fichier) {
        essai = gerer.essayer(PILOTE, version, new GererLesFormatsDeFacture.CommandeEssai(null, octets(fichier)));
    }

    @Quand("le pilote active la version 1")
    public void activer() {
        tenter(() -> gerer.activer(PILOTE, version, "Format reçu de l'EÉSAD"));
    }

    @Quand("le pilote revient au format hérité pour l'EÉSAD")
    public void retablir() {
        gerer.retablir(PILOTE, eesad, "Retour au format commun");
    }

    @Quand("le prestataire est facturé par le fichier {string}")
    public void importer(String fichier) {
        importer(octets(fichier));
    }

    @Quand("le prestataire est facturé par un fichier de plus de 2 Mio")
    public void importerDemesure() {
        importer(new byte[FichierDeFacture.TAILLE_MAXIMALE + 1]);
    }

    private void importer(byte[] fichier) {
        tenter(() -> facture = rapprocher.importer(PILOTE, new RapprocherLesFactures.Reception(eesad, "F-1",
                LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), fichier)));
    }

    @Quand("une intervenante décrit un format")
    public void decrireSansPermission() {
        tenter(() -> gerer.enregistrer(new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), new GererLesFormatsDeFacture.CommandeFormat(eesad, "Minutes",
                minutes())));
    }

    @Alors("la facture se lit au format {string} et toutes ses lignes concordent")
    public void concorde(String format) {
        assertThat(refus).isNull();
        assertThat(facture.lignesEnEcart()).isZero();
        assertThat(rapprocher.formatEnVigueur(PILOTE, eesad).nom()).isEqualTo(format);
        assertThat(factures.getLast().format().isPresent()).isEqualTo(!"TFP1".equals(format));
    }

    @Alors("l'essai signale {string}")
    public void essaiSignale(String extrait) {
        assertThat(essai.reussi()).isFalse();
        assertThat(essai.erreurs()).singleElement().asString().contains(extrait);
    }

    @Alors("côté format, le geste est refusé par la règle {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("côté format, l'accès est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("aucune facture n'a été créée")
    public void aucuneFacture() {
        assertThat(factures).isEmpty();
    }

    @Alors("l'historique des formats compte {int} mises en vigueur")
    public void historique(int attendues) {
        assertThat(gerer.formats(PILOTE).historique()).hasSize(attendues);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RegleMetierViolee | AccesRefuse refuse) {
            refus = refuse;
        }
    }

    private static byte[] octets(String fichier) {
        return fichier.replace("\\n", "\n").getBytes(StandardCharsets.UTF_8);
    }

    /** Les factures reçues, en mémoire. */
    private final class FacturesEnMemoire implements DepotFactures {

        @Override
        public void enregistrer(FactureDePrestataire nouvelle) {
            factures.add(nouvelle);
        }

        @Override
        public void decider(FactureDePrestataire decidee) {
            throw new UnsupportedOperationException("aucune décision dans ces scénarios");
        }

        @Override
        public Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID id) {
            return Optional.empty();
        }

        @Override
        public List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> qui, int limite) {
            return List.copyOf(factures);
        }
    }

    /** Les tarifs viennent des faits : aucun n'est inscrit ici. */
    private static final class AucunTarif implements DepotTarifs {

        @Override
        public void ajouter(Tarif tarif) {
            throw new UnsupportedOperationException("aucun tarif ajouté dans ces scénarios");
        }

        @Override
        public List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
            return List.of();
        }
    }
}
