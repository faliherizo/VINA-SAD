package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture.LigneRapprochee;
import ca.vinaitsolution.telesoin.domain.facturation.RegistreDesFormats;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports de la facturation des partenaires portés en JPA au lot h-6 (US-609-h6, ADR-0229) — tarifs,
 * factures et leurs lignes, décisions, services facturés, formats d'import et grilles tarifaires —, joué sur chaque
 * SGBD : chaque écrit se relit à l'identique, montants au cent près et quantités à l'échelle de la colonne (deux
 * décimales) sur l'un comme sur l'autre; un numéro de facture ou de grille déjà reçu et une seconde décision sont
 * refusés; rien ne franchit l'établissement.
 */
public interface ContratDeLaFacturationDesPartenaires extends PartenairesDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotFactures depotDesFactures();

    DepotTarifs depotDesTarifs();

    ServicesFactures servicesFactures();

    DepotFormatsDeFacture depotDesFormats();

    DepotGrillesTarifaires depotDesGrilles();

    private DepotFactures factures() {
        return sousLaPortee(DepotFactures.class, depotDesFactures());
    }

    private DepotTarifs tarifs() {
        return sousLaPortee(DepotTarifs.class, depotDesTarifs());
    }

    private String codeDe(IdentifiantValeur valeur) {
        return jdbcDeLApplication().queryForObject("select code from valeur_referentiel where id = ?", String.class,
                dialecte().versBase(valeur.valeur()));
    }

    private static Tarif tarif(EntenteDePartenariat entente, IdentifiantValeur service, long prix, LocalDate du) {
        return new Tarif(UUID.randomUUID(), entente.etablissement(), entente.identifiant(), service,
                UniteDeTarif.HEURE, prix, du, Optional.empty(), "pil.roy", a(2));
    }

    private static LigneRapprochee ligne(int rang, String nam, String code, String quantite, long cents,
                                         Set<EcartDeFacture> ecarts) {
        return new LigneRapprochee(new LigneDeFacture(rang, nam, JOUR.plusDays(rang), code, new BigDecimal(quantite),
                cents, Optional.of(UniteDeTarif.HEURE)), ecarts, ecarts.isEmpty() ? Optional.empty()
                : Optional.of(cents - 1));
    }

    private static FactureDePrestataire facture(Partenaire partenaire, String numero, int minutes,
                                                List<LigneRapprochee> lignes) {
        return new FactureDePrestataire(UUID.randomUUID(), partenaire.etablissement(), partenaire.identifiant(),
                numero, JOUR, JOUR.plusDays(30), "agent.fact", a(minutes), lignes, Optional.empty());
    }

    @Test
    @DisplayName("factures : relues avec leurs lignes dans l'ordre, montants au cent près, quantités à deux "
            + "décimales; un numéro déjà reçu et une seconde décision refusés; les plus récentes d'abord")
    default void facturesEtDecisions() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur aide = valeur(ici, "service");
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", aide);
        Partenaire coop = partenaireInscrit(ici, "Coop de soutien", aide);
        LigneRapprochee exacte = ligne(1, "ROYR40010199", "AIDE", "1.50", 4_275, Set.of());
        LigneRapprochee enEcart = ligne(2, "COTM40010199", "BAIN", "0.25", 1,
                Set.of(EcartDeFacture.USAGER_INCONNU, EcartDeFacture.MONTANT_HORS_TARIF));
        FactureDePrestataire ancienne = facture(eesad, "F-001", 10, List.of(exacte, enEcart));
        FactureDePrestataire recente = facture(eesad, "F-002", 20, List.of(exacte));
        FactureDePrestataire deLaCoop = facture(coop, "F-001", 30, List.of(exacte));
        List.of(ancienne, recente, deLaCoop).forEach(factures()::enregistrer);
        FactureDePrestataire decidee = ancienne.decider(new FactureDePrestataire.Decision(
                FactureDePrestataire.Issue.APPROUVEE, "Écarts justifiés", "agent.fact", a(40)));
        factures().decider(decidee);

        assertThatThrownBy(() -> factures().enregistrer(facture(eesad, "F-001", 50, List.of(exacte))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> factures().decider(decidee)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(factures().parIdentifiant(dans(ici), ancienne.identifiant())).contains(decidee);
        assertThat(factures().recentes(dans(ici), Optional.empty(), 2)).containsExactly(deLaCoop, recente);
        assertThat(factures().recentes(dans(ici), Optional.of(eesad.identifiant()), 5))
                .containsExactly(recente, decidee);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(factures().parIdentifiant(dans(ailleurs), ancienne.identifiant())).isEmpty();
        assertThat(factures().recentes(dans(ailleurs), Optional.empty(), 5)).isEmpty();
    }

    @Test
    @DisplayName("quantités : ramenées à deux décimales, arrondies au plus proche, à l'identique sur chaque SGBD")
    default void echelleDesQuantites() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", valeur(ici, "service"));
        FactureDePrestataire facture = facture(eesad, "F-ARRONDI", 10, List.of(ligne(1, "ROYR40010199", "AIDE", "2",
                5_700, Set.of()), ligne(2, "ROYR40010199", "AIDE", "1.255", 3_577, Set.of()),
                ligne(3, "ROYR40010199", "AIDE", "12345678.99", 99_999_999_999L, Set.of())));
        factures().enregistrer(facture);

        List<BigDecimal> quantites = factures().parIdentifiant(dans(ici), facture.identifiant()).orElseThrow()
                .lignes().stream().map(lue -> lue.ligne().quantite()).toList();

        assertThat(quantites).containsExactly(new BigDecimal("2.00"), new BigDecimal("1.26"),
                new BigDecimal("12345678.99"));
        assertThat(factures().parIdentifiant(dans(ici), facture.identifiant()).orElseThrow().lignes())
                .extracting(lue -> lue.ligne().montantEnCents()).containsExactly(5_700L, 3_577L, 99_999_999_999L);
    }

    @Test
    @DisplayName("tarifs et grilles : relus par partenaire, du plus ancien au plus récent; une grille met ses tarifs "
            + "en vigueur, un numéro de grille déjà reçu est refusé")
    default void tarifsEtGrilles() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur aide = valeur(ici, "service");
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", aide);
        EntenteDePartenariat entente = ententeInscrite(eesad, aide);
        Tarif ancien = tarif(entente, aide, 4_250, LocalDate.of(2026, 1, 1));
        tarifs().ajouter(ancien);
        Tarif recent = tarif(entente, aide, 4_575, LocalDate.of(2026, 7, 1));
        GrilleTarifaire premiere = new GrilleTarifaire(UUID.randomUUID(), ici, eesad.identifiant(), 1,
                DossierUsagerDuContratJpa.namNeuf(), 1, "Indexation de juillet", "pil.roy", a(3));
        DepotGrillesTarifaires grilles = sousLaPortee(DepotGrillesTarifaires.class, depotDesGrilles());
        grilles.mettreEnVigueur(premiere, List.of(recent));
        GrilleTarifaire seconde = new GrilleTarifaire(UUID.randomUUID(), ici, eesad.identifiant(), 2,
                DossierUsagerDuContratJpa.namNeuf(), 1, "Correction", "pil.roy", a(4));
        grilles.mettreEnVigueur(seconde, List.of(tarif(entente, aide, 4_600, LocalDate.of(2026, 9, 1))));

        assertThatThrownBy(() -> grilles.mettreEnVigueur(new GrilleTarifaire(UUID.randomUUID(), ici,
                eesad.identifiant(), 2, "doublon", 1, "Doublon", "pil.roy", a(5)), List.of()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(tarifs().duPartenaire(dans(ici), eesad.identifiant())).hasSize(3).startsWith(ancien, recent);
        assertThat(grilles.duPartenaire(dans(ici), eesad.identifiant())).containsExactly(seconde, premiere);
        assertThat(lignes("tarif_de_grille", "grille_id", premiere.identifiant())).isOne();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(tarifs().duPartenaire(dans(ailleurs), eesad.identifiant())).isEmpty();
        assertThat(grilles.duPartenaire(dans(ailleurs), eesad.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("formats d'import : versions, essais et mises en vigueur relus dans l'ordre, la description JSON "
            + "à l'identique; un retrait sans format ni prestataire se relit tel quel")
    default void formatsDeFacture() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", valeur(ici, "service"));
        FormatDeFacture commun = new FormatDeFacture(UUID.randomUUID(), ici, Optional.empty(), 1, "TFP-1",
                DescriptionDeFormat.tfp1(), "pil.roy", a(1));
        FormatDeFacture propre = new FormatDeFacture(UUID.randomUUID(), ici, Optional.of(eesad.identifiant()), 1,
                "EÉSAD", DescriptionDeFormat.tfp1(), "pil.roy", a(2));
        EssaiDeFormat essai = new EssaiDeFormat(UUID.randomUUID(), propre.identifiant(),
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", 120, 3, "pil.roy", a(3));
        MiseEnVigueurDeFormat miseEnVigueur = new MiseEnVigueurDeFormat(UUID.randomUUID(),
                Optional.of(eesad.identifiant()), Optional.of(propre.identifiant()), "Nouveau logiciel", "pil.roy",
                a(4));
        MiseEnVigueurDeFormat retrait = new MiseEnVigueurDeFormat(UUID.randomUUID(), Optional.empty(),
                Optional.empty(), "Retour au format commun", "pil.roy", a(4));
        DepotFormatsDeFacture formats = sousLaPortee(DepotFormatsDeFacture.class, depotDesFormats());
        formats.enregistrer(propre);
        formats.enregistrer(commun);
        formats.consigner(ici, essai);
        formats.consigner(ici, miseEnVigueur);
        formats.consigner(ici, retrait);

        assertThat(formats.registre(dans(ici))).isEqualTo(new RegistreDesFormats(List.of(commun, propre),
                List.of(essai), List.of(miseEnVigueur, retrait)));
        assertThat(formats.registre(dans(etablissementNeuf()))).isEqualTo(RegistreDesFormats.vide());
    }

    @Test
    @DisplayName("services facturés : chaque ligne de la période avec son prestataire sous son dernier nom, son usager "
            + "retrouvé par le NAM et son service par le code ou le code externe; rien hors de l'établissement")
    default void servicesFacturesSurLaPeriode() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur offert = valeurDeReferentiel(ici, "service-offert", null);
        IdentifiantValeur externe = valeurDeReferentiel(ici, "service-offert", null);
        jdbcDeLApplication().update("update valeur_referentiel set code_externe = 'EXT-42' where id = ?",
                dialecte().versBase(externe.valeur()));
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", valeur(ici, "service"));
        sous(ici, () -> depotDesPartenaires().ajouterUneVersion(eesad.identifiant(), eesad.modifier(
                PartenairesDuContratJpa.fiche("EÉSAD Haute-Ville", valeur(ici, "type-partenaire"),
                        Set.of(valeur(ici, "service")), Set.of("Montcalm")), "pil.cote", a(5))));
        String nam = DossierUsagerDuContratJpa.namNeuf();
        IdentifiantUsager rita = usagerNomme(ici, "Rita", "Roy", LocalDate.of(1940, 1, 1), nam);
        FactureDePrestataire facture = facture(eesad, "F-100", 10, List.of(
                ligne(1, nam, codeDe(offert), "1.00", 4_250, Set.of()),
                ligne(2, "INCO40010199", "EXT-42", "1.00", 4_250, Set.of(EcartDeFacture.USAGER_INCONNU)),
                ligne(3, nam, "INCONNU", "1.00", 4_250, Set.of(EcartDeFacture.SERVICE_INCONNU,
                        EcartDeFacture.TARIF_ABSENT))));
        factures().enregistrer(facture);
        ServicesFactures services = sousLaPortee(ServicesFactures.class, servicesFactures());

        assertThat(services.du(dans(ici), JOUR, JOUR.plusDays(30))).containsExactly(
                new ServiceFacture("F-100", "EÉSAD Haute-Ville", 1, Optional.of(rita), JOUR.plusDays(1),
                        Optional.of(offert), codeDe(offert), List.of()),
                new ServiceFacture("F-100", "EÉSAD Haute-Ville", 2, Optional.empty(), JOUR.plusDays(2),
                        Optional.of(externe), "EXT-42", List.of(EcartDeFacture.USAGER_INCONNU.enClair())),
                new ServiceFacture("F-100", "EÉSAD Haute-Ville", 3, Optional.of(rita), JOUR.plusDays(3),
                        Optional.empty(), "INCONNU", List.of(EcartDeFacture.SERVICE_INCONNU.enClair(),
                        EcartDeFacture.TARIF_ABSENT.enClair())));
        assertThat(services.du(dans(ici), JOUR.plusDays(10), JOUR.plusDays(30))).isEmpty();
        assertThat(services.du(dans(etablissementNeuf()), JOUR, JOUR.plusDays(30))).isEmpty();
    }
}
