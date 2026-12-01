package ca.vinaitsolution.telesoin.application.facturation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.FichierDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.LectureDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Le rapprochement des factures de prestataires (critère 9.1, ADR-0067) : les tarifs des ententes, l'import d'une
 * facture au format en vigueur pour son prestataire (ADR-0110), son rapprochement automatique avec l'autorisé (ententes, mandats) et le réalisé (services
 * rendus), le rapport de ses écarts, et sa décision motivée. Chaque geste est journalisé : une facture nomme des usagers.
 */
public class RapprocherLesFactures {

    static final String RAPPROCHER = "facturation.factures.rapprocher";
    static final int LIMITE = 200;
    static final String LIVRE = "TFP1";

    private final Registres registres;
    private final Function<IdentifiantEtablissement, ZoneId> fuseaux;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Les factures, les tarifs, les faits à rapprocher, le répertoire des partenaires et les formats d'import. */
    public record Registres(DepotFactures factures, DepotTarifs tarifs, FaitsDeFacturation faits,
                            DepotPartenaires partenaires, DepotFormatsDeFacture formats) {
    }

    public RapprocherLesFactures(Registres registres, Function<IdentifiantEtablissement, ZoneId> fuseaux,
                                 Clock horloge, Supplier<UUID> identifiants) {
        this.registres = registres;
        this.fuseaux = fuseaux;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Une facture reçue : son prestataire, son numéro, sa période et son fichier, tel quel (base64 en JSON). */
    public record Reception(UUID partenaire, String numero, LocalDate du, LocalDate au, byte[] fichier) {
    }

    /** Un tarif : l'entente, le service, l'unité, le prix en cents et sa période. */
    public record CommandeTarif(UUID entente, UUID service, UniteDeTarif unite, long prixEnCents, LocalDate du,
                                LocalDate au) {
    }

    public record VueTarif(String identifiant, String entente, String service, String unite, long prixEnCents,
                           String du, String au) {
    }

    /** Le format en vigueur; {@code version} absente : le format livré. */
    public record VueFormatEnVigueur(String nom, Integer version) {
    }

    public record VueLigne(int rang, String nam, String jour, String service, String quantite, long montantEnCents,
                           Long montantAttenduEnCents, List<String> ecarts, List<String> libellesDEcarts) {
    }

    public record VueFacture(String identifiant, String partenaire, String numero, String du, String au,
                             String recueLe, long montantEnCents, long montantEnEcartEnCents, long lignesEnEcart,
                             int lignes, String decision, String motif, String decideePar, List<VueLigne> detail) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_TARIFS)
    public VueTarif ajouterUnTarif(ContexteAutorisation contexte, UUID partenaire, CommandeTarif commande) {
        exiger(contexte);
        EntenteDePartenariat entente = registres.partenaires().ententes(contexte, partenaire).stream()
                .filter(candidate -> candidate.identifiant().equals(commande.entente())).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.facturation.entente-introuvable-partenaire",
                        "Entente introuvable pour ce partenaire."));
        IdentifiantValeur service = new IdentifiantValeur(commande.service());
        if (!entente.services().contains(service)) {
            throw new RegleMetierViolee("refus.application.facturation.entente-couvre-service-tarif-applique",
                    "L'entente ne couvre pas ce service : un tarif ne s'y applique pas.");
        }
        Tarif tarif = new Tarif(identifiants.get(), contexte.etablissement(), entente.identifiant(), service,
                commande.unite(), commande.prixEnCents(), commande.du(), Optional.ofNullable(commande.au()),
                contexte.identifiantUtilisateur(), horloge.instant());
        registres.tarifs().ajouter(tarif);
        return vue(tarif);
    }

    public List<VueTarif> tarifs(ContexteAutorisation contexte, UUID partenaire) {
        exiger(contexte);
        return registres.tarifs().duPartenaire(contexte, partenaire).stream().map(RapprocherLesFactures::vue).toList();
    }

    @Journalise(ActeJournalise.IMPORTER_UNE_FACTURE)
    public VueFacture importer(ContexteAutorisation contexte, Reception reception) {
        exiger(contexte);
        registres.partenaires().partenaire(contexte, reception.partenaire())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.facturation.partenaire-introuvable",
                        "Partenaire introuvable."));
        if (reception.du() == null || reception.au() == null) {
            throw new RegleMetierViolee("refus.application.facturation.indiquez-periode-facturee",
                    "Indiquez la période facturée.");
        }
        Optional<FormatDeFacture> format = registres.formats().registre(contexte).enVigueur(reception.partenaire());
        LectureDeFacture.Lecture lecture = lire(reception, format);
        List<RapprochementDeFacture.LigneRapprochee> rapprochees = RapprochementDeFacture.rapprocher(lecture.lignes(),
                registres.faits().faits(contexte, reception.partenaire(), reception.du(), reception.au(),
                        lecture.lignes().stream().map(LigneDeFacture::nam).collect(java.util.stream.Collectors.toSet())),
                fuseaux.apply(contexte.etablissement()));
        FactureDePrestataire facture = new FactureDePrestataire(identifiants.get(), contexte.etablissement(),
                reception.partenaire(), reception.numero(), reception.du(), reception.au(),
                contexte.identifiantUtilisateur(), horloge.instant(), rapprochees, Optional.empty(),
                format.map(FormatDeFacture::identifiant));
        registres.factures().enregistrer(facture);
        return vue(facture, true);
    }

    private static LectureDeFacture.Lecture lire(Reception reception, Optional<FormatDeFacture> format) {
        LectureDeFacture.Lecture lecture = LectureDeFacture.lire(format.map(FormatDeFacture::description)
                .orElseGet(DescriptionDeFormat::tfp1), new FichierDeFacture(reception.partenaire(), reception.fichier()));
        if (!lecture.erreurs().isEmpty()) {
            throw new RegleMetierViolee("refus.application.facturation.facture-illisible",
                    "La facture ne se lit pas — {{erreurs}}", ParametreDeRefus.texte("erreurs", String.join(" ",
                    lecture.erreurs().subList(0, Math.min(5, lecture.erreurs().size())))));
        }
        lecture.lues().stream().filter(lue -> lue.ligne().jour().isBefore(reception.du())
                || lue.ligne().jour().isAfter(reception.au())).findFirst().ifPresent(hors -> {
                    throw new RegleMetierViolee("refus.application.facturation.ligne-hors-periode-facturee",
                            "La ligne {{hors}} est hors de la période facturée.",
                            ParametreDeRefus.texte("hors", String.valueOf(hors.numero())));
                });
        return lecture;
    }

    /** Le format qui lira les factures de ce prestataire. */
    public VueFormatEnVigueur formatEnVigueur(ContexteAutorisation contexte, UUID partenaire) {
        exiger(contexte);
        return registres.formats().registre(contexte).enVigueur(partenaire)
                .map(format -> new VueFormatEnVigueur(format.nom(), format.numero()))
                .orElseGet(() -> new VueFormatEnVigueur(LIVRE, null));
    }

    @Journalise(ActeJournalise.CONSULTER_LES_FACTURES)
    public List<VueFacture> factures(ContexteAutorisation contexte, UUID partenaire) {
        exiger(contexte);
        return registres.factures().recentes(contexte, Optional.ofNullable(partenaire), LIMITE).stream()
                .map(facture -> vue(facture, false)).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_FACTURES)
    public VueFacture facture(ContexteAutorisation contexte, UUID identifiant) {
        exiger(contexte);
        return vue(trouver(contexte, identifiant), true);
    }

    @Journalise(ActeJournalise.DECIDER_UNE_FACTURE)
    public VueFacture decider(ContexteAutorisation contexte, UUID identifiant, FactureDePrestataire.Issue issue,
                              String motif) {
        exiger(contexte);
        FactureDePrestataire decidee = trouver(contexte, identifiant).decider(new FactureDePrestataire.Decision(issue,
                motif, contexte.identifiantUtilisateur(), horloge.instant()));
        registres.factures().decider(decidee);
        return vue(decidee, true);
    }

    private static void exiger(ContexteAutorisation contexte) {
        contexte.exigerPermission(RAPPROCHER, Role.ROLE_TS_PILOTAGE);
    }

    private FactureDePrestataire trouver(ContexteAutorisation contexte, UUID identifiant) {
        return registres.factures().parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.facturation.facture-introuvable",
                        "Facture introuvable."));
    }

    private static VueTarif vue(Tarif tarif) {
        return new VueTarif(tarif.identifiant().toString(), tarif.entente().toString(), tarif.service().valeur()
                .toString(), tarif.unite().name(), tarif.prixEnCents(), tarif.du().toString(),
                tarif.au().map(LocalDate::toString).orElse(null));
    }

    private static VueFacture vue(FactureDePrestataire facture, boolean avecDetail) {
        Optional<FactureDePrestataire.Decision> decision = facture.decision();
        return new VueFacture(facture.identifiant().toString(), facture.partenaire().toString(), facture.numero(),
                facture.du().toString(), facture.au().toString(), facture.recueLe().toString(), facture.montantFacture(),
                facture.montantEnEcart(), facture.lignesEnEcart(), facture.lignes().size(),
                decision.map(retenue -> retenue.issue().name()).orElse(null),
                decision.map(FactureDePrestataire.Decision::motif).filter(motif -> !motif.isEmpty()).orElse(null),
                decision.map(FactureDePrestataire.Decision::par).orElse(null),
                avecDetail ? facture.lignes().stream().map(RapprocherLesFactures::vue).toList() : List.of());
    }

    private static VueLigne vue(RapprochementDeFacture.LigneRapprochee rapprochee) {
        LigneDeFacture ligne = rapprochee.ligne();
        List<EcartDeFacture> ecarts = rapprochee.ecarts().stream().sorted().toList();
        return new VueLigne(ligne.rang(), ligne.nam(), ligne.jour().toString(), ligne.codeDeService(),
                ligne.quantite().toPlainString(), ligne.montantEnCents(), rapprochee.montantAttendu().orElse(null),
                ecarts.stream().map(Enum::name).toList(), ecarts.stream().map(EcartDeFacture::enClair).toList());
    }
}
