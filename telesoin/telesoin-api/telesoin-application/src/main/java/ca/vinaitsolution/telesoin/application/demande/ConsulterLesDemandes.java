package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDetail;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VuePlanIssu;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.JalonsDeLaDemande;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * File de travail des demandes et lecture d'une demande (critères 2.1 et 2.3 du Devis, ADR-0029).
 *
 * <p>La file se filtre par catégorie — nouvelles, urgentes, incomplètes, assignées, en attente,
 * échues —, par service et par territoire (US-574), avec un compteur par catégorie; elle est paginée et filtrée en base dans la
 * portée de la personne. Une demande se lit avec son historique complet et ses jalons.
 */
public class ConsulterLesDemandes {

    private final AccesAuxDemandes acces;
    private final PlansIssusDesDemandes plans;

    /** Sans plans d'intervention lisibles : une demande se lit sans les plans qui en découlent. */
    public ConsulterLesDemandes(SourcesDesDemandes sources) {
        this(sources, PlansIssusDesDemandes.AUCUN);
    }

    /** @param plans les plans d'intervention, lus pour nommer ceux qui découlent d'une demande (ADR-0124) */
    public ConsulterLesDemandes(SourcesDesDemandes sources, PlansIssusDesDemandes plans) {
        this.acces = new AccesAuxDemandes(sources);
        this.plans = plans;
    }

    /**
     * Ce que la personne choisit pour lire la file : catégorie, service et territoire, chacun facultatif.
     *
     * @param categorie  {@link CategorieDeFile} attendue; toutes les demandes ouvertes si absente
     * @param service    valeur du référentiel des services offerts, pour n'en regarder qu'un
     * @param territoire code d'un territoire de l'établissement, pour n'en regarder qu'un (US-574, Q-E02-1)
     */
    public record FiltreDeLaFile(String categorie, UUID service, String territoire) {
    }

    /** Une page de la file, filtrée en base dans la portée de la personne. */
    @Journalise(ActeJournalise.CONSULTER_LA_FILE_DES_DEMANDES)
    public Page<VueDemande> file(ContexteAutorisation contexte, FiltreDeLaFile filtre, Pagination pagination) {
        AccesAuxDemandes.exigerLaConsultation(contexte);
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        DepotDemandes.Critere critere = new DepotDemandes.Critere(categorie(filtre.categorie()),
                Optional.ofNullable(filtre.service()).map(IdentifiantValeur::new),
                territoire(contexte, filtre.territoire()), lecture(contexte, redaction));
        Page<DemandeDeService> page = acces.sources().demandes().file(contexte, critere,
                acces.porteeDe(contexte, AccesAuxDemandes.CONSULTER), pagination);
        redaction.nommer(RedactionDesVues.usagersDe(page.elements()));
        return page.transformer(redaction::demande);
    }

    /** Le nombre de demandes de chaque catégorie, dans la même portée que la file. */
    public Map<String, Long> compteurs(ContexteAutorisation contexte) {
        AccesAuxDemandes.exigerLaConsultation(contexte);
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        Map<CategorieDeFile, Long> lus = acces.sources().demandes().compteurs(contexte, lecture(contexte, redaction),
                acces.porteeDe(contexte, AccesAuxDemandes.CONSULTER));
        Map<String, Long> compteurs = new LinkedHashMap<>();
        Arrays.stream(CategorieDeFile.values()).forEach(c -> compteurs.put(c.name(), lus.getOrDefault(c, 0L)));
        return compteurs;
    }

    /**
     * Une demande, son historique en ajout seul et ses jalons (critère 2.3). La lecture est tracée :
     * une demande dit de qui il s'agit et ce qu'on lui veut.
     */
    @Journalise(ActeJournalise.CONSULTER_UNE_DEMANDE)
    public VueDetail consulter(ContexteAutorisation contexte, String identifiant) {
        AccesAuxDemandes.exigerLaConsultation(contexte);
        DemandeDeService demande = acces.demande(contexte, identifiant, AccesAuxDemandes.CONSULTER);
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        DefinitionDeCycleDeVie cycle = redaction.cycleDe(demande);
        List<EvenementDeDemande> historique = acces.sources().demandes().historique(contexte, demande.identifiant());
        List<VuePlanIssu> issus = plans.issusDe(contexte, demande.usager(), demande.identifiant()).stream()
                .map(plan -> new VuePlanIssu(plan.identifiant().toString(), plan.usager().toString(), plan.type(),
                        plan.titre()))
                .toList();
        return new VueDetail(redaction.demande(demande),
                RedactionDesVues.jalons(JalonsDeLaDemande.de(demande.recueA(), historique)),
                historique.stream().map(ligne -> redaction.evenement(ligne, cycle)).toList(), issus);
    }

    private DepotDemandes.Lecture lecture(ContexteAutorisation contexte, RedactionDesVues redaction) {
        return new DepotDemandes.Lecture(acces.maintenant(contexte), redaction.valeurs().urgentes());
    }

    /**
     * Le territoire choisi, tel que l'établissement le déclare. Un code inconnu de l'établissement est refusé
     * plutôt que de rendre une file vide : une file vide dirait « aucune demande » là où le filtre est faux. Un
     * territoire désactivé reste un filtre permis — des demandes y ont été reçues avant sa désactivation.
     */
    private Optional<String> territoire(ContexteAutorisation contexte, String saisi) {
        if (saisi == null || saisi.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(acces.sources().organisation().territoire(contexte, saisi.strip())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.demande.territoire-de-la-file-inconnu",
                        "Territoire inconnu de l'établissement : « {{saisi}} »; choisissez un territoire de la liste.",
                        ParametreDeRefus.texte("saisi", saisi.strip())))
                .code());
    }

    private static CategorieDeFile categorie(String saisie) {
        if (saisie == null || saisie.isBlank()) {
            return CategorieDeFile.OUVERTES;
        }
        return Arrays.stream(CategorieDeFile.values()).filter(c -> c.name().equals(saisie.strip())).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.demande.categorie-file-inconnue-attendue",
                        "Catégorie de file inconnue : « {{saisie}} »; attendue : {{categorieDeFile}}.",
                        ParametreDeRefus.texte("saisie", String.valueOf(saisie)),
                        ParametreDeRefus.texte("categorieDeFile", String.valueOf(Arrays.toString(CategorieDeFile.values())))));
    }
}
