package ca.vinaitsolution.telesoin.application.dictionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034).
 *
 * <p>Il documente les valeurs de deux référentiels existants — types d'intervention et services offerts —
 * sans les dupliquer : chaque fiche se rattache à une valeur, et en reprend le code, le libellé, l'état et
 * le code externe tels que le référentiel les tient. Elle y ajoute la définition, l'unité de mesure, la
 * durée normée, la période de validité et les correspondances datées vers les nomenclatures de
 * l'établissement (I-CLSC, nomenclature locale…). La consultation est ouverte à qui produit des rapports;
 * la modification est réservée à l'administration, et journalisée.
 */
public class GererLeDictionnaireDesInterventions {

    private final DepotDictionnaire depot;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    public GererLeDictionnaireDesInterventions(DepotDictionnaire depot, ConsulterLesReferentiels referentiels,
                                              CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /** Une valeur du référentiel désignée par sa liste et son identifiant. */
    public record Valeur(String type, UUID identifiant) {
    }

    public record SaisieDeDefinition(String definition, UUID unite, Integer dureeNormeeMinutes, LocalDate valideDu,
                                     LocalDate valideAu) {
    }

    public record SaisieDeCorrespondance(UUID nomenclature, String code, String libelle, LocalDate valideDu,
                                         LocalDate valideAu) {
    }

    public record VueChoix(String identifiant, String code, String libelle) {
    }

    /** @param retiree vrai si elle a été retirée, saisie par erreur : elle n'a valu aucun jour (US-608) */
    public record VueCorrespondance(String identifiant, VueChoix nomenclature, String code, String libelle,
                                    LocalDate valideDu, LocalDate valideAu, boolean enVigueur, boolean retiree) {
    }

    /**
     * Une fiche : la valeur telle que son référentiel la tient, puis ce que le dictionnaire y ajoute
     * ({@code definition} nulle tant que personne ne l'a documentée).
     */
    public record VueFiche(String type, String valeur, String code, String libelle, boolean active, String codeExterne,
                           String definition, VueChoix unite, Integer dureeNormeeMinutes, LocalDate valideDu,
                           LocalDate valideAu, List<VueCorrespondance> correspondances) {
    }

    /** Toutes les valeurs documentables, documentées ou non, par liste puis dans l'ordre du référentiel. */
    public List<VueFiche> consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission("referentiel.dictionnaire.consulter", Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_EXTRACTION, Role.ROLE_TS_ADMINISTRATION);
        Map<IdentifiantValeur, EntreeDuDictionnaire> fiches = depot.entrees(contexte.etablissement()).stream()
                .collect(Collectors.toMap(EntreeDuDictionnaire::valeur, Function.identity()));
        Function<IdentifiantValeur, VueChoix> unites = choix(contexte, EntreeDuDictionnaire.REFERENTIEL_DES_UNITES);
        Function<IdentifiantValeur, VueChoix> nomenclatures = choix(contexte,
                EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES);
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        List<VueFiche> vues = new ArrayList<>();
        for (String type : typesDocumentes(contexte)) {
            for (ValeurDeReferentiel valeur : referentiels.referentiel(contexte.etablissement(), type).valeurs()) {
                vues.add(fiche(type, valeur, Optional.ofNullable(fiches.get(valeur.id())), unites, nomenclatures,
                        aujourdHui));
            }
        }
        return vues;
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS)
    public void definir(ContexteAutorisation contexte, Valeur valeur, SaisieDeDefinition saisie) {
        exigerLAdministration(contexte);
        ValeurDeReferentiel documentee = documentable(contexte, valeur);
        if (saisie.unite() != null) {
            referentiels.exigerActive(contexte.etablissement(), EntreeDuDictionnaire.REFERENTIEL_DES_UNITES,
                    saisie.unite());
        }
        LocalDate du = saisie.valideDu() == null ? calendrier.aujourdHui(contexte.etablissement()) : saisie.valideDu();
        EntreeDuDictionnaire.Definition definition = new EntreeDuDictionnaire.Definition(saisie.definition(),
                saisie.unite() == null ? null : new IdentifiantValeur(saisie.unite()), saisie.dureeNormeeMinutes(),
                new PeriodeDeValidite(du, saisie.valideAu()));
        Instant maintenant = maintenant(contexte);
        EntreeDuDictionnaire entree = depot.entree(contexte.etablissement(), documentee.id())
                .map(existante -> existante.definir(definition, contexte.identifiantUtilisateur(), maintenant))
                .orElseGet(() -> EntreeDuDictionnaire.nouvelle(identifiants.get(), contexte.etablissement(),
                        valeur.type(), documentee.id(), definition, contexte.identifiantUtilisateur(), maintenant));
        depot.enregistrer(entree);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS)
    public void ajouterUneCorrespondance(ContexteAutorisation contexte, Valeur valeur, SaisieDeCorrespondance saisie) {
        exigerLAdministration(contexte);
        EntreeDuDictionnaire entree = documentee(contexte, valeur);
        referentiels.exigerActive(contexte.etablissement(), EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES,
                saisie.nomenclature());
        LocalDate du = saisie.valideDu() == null ? calendrier.aujourdHui(contexte.etablissement()) : saisie.valideDu();
        Correspondance correspondance = new Correspondance(identifiants.get(),
                new IdentifiantValeur(saisie.nomenclature()), saisie.code(), saisie.libelle(),
                new PeriodeDeValidite(du, saisie.valideAu()), contexte.identifiantUtilisateur(), maintenant(contexte));
        depot.enregistrer(entree.ajouter(correspondance));
    }

    /** Ferme une correspondance ce jour-là, aujourd'hui par défaut; elle reste lisible pour le passé. */
    @Journalise(ActeJournalise.ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS)
    public void fermerUneCorrespondance(ContexteAutorisation contexte, Valeur valeur, String correspondance,
                                        LocalDate le) {
        exigerLAdministration(contexte);
        EntreeDuDictionnaire entree = documentee(contexte, valeur);
        LocalDate jour = le == null ? calendrier.aujourdHui(contexte.etablissement()) : le;
        depot.enregistrer(entree.fermer(cle(correspondance, "Correspondance"), jour, contexte.identifiantUtilisateur(),
                maintenant(contexte)));
    }

    /**
     * Retire une correspondance saisie par erreur, tant que son premier jour n'est pas passé (US-608) : la
     * nomenclature peut recevoir le bon code dès aujourd'hui, sans attendre le lendemain d'une fermeture.
     */
    @Journalise(ActeJournalise.ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS)
    public void retirerUneCorrespondance(ContexteAutorisation contexte, Valeur valeur, String correspondance) {
        exigerLAdministration(contexte);
        EntreeDuDictionnaire entree = documentee(contexte, valeur);
        depot.enregistrer(entree.retirer(cle(correspondance, "Correspondance"),
                calendrier.aujourdHui(contexte.etablissement()), contexte.identifiantUtilisateur(),
                maintenant(contexte)));
    }

    private static void exigerLAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("referentiel.dictionnaire.administrer", Role.ROLE_TS_ADMINISTRATION);
    }

    private List<String> typesDocumentes(ContexteAutorisation contexte) {
        List<String> offerts = referentiels.typesOfferts(contexte);
        return EntreeDuDictionnaire.TYPES_DOCUMENTES.stream().filter(offerts::contains).toList();
    }

    /** La valeur d'un référentiel documenté et offert à l'établissement; « introuvable » sinon. */
    private ValeurDeReferentiel documentable(ContexteAutorisation contexte, Valeur valeur) {
        if (valeur.type() == null || !typesDocumentes(contexte).contains(valeur.type())) {
            throw new RegleMetierViolee("refus.application.dictionnaire.dictionnaire-documente-types-intervention-services-offerts",
                    "Le dictionnaire documente les types d'intervention et les services offerts.");
        }
        if (valeur.identifiant() == null) {
            throw new RessourceIntrouvable("refus.application.dictionnaire.valeur-introuvable", "Valeur introuvable.");
        }
        return referentiels.referentiel(contexte.etablissement(), valeur.type())
                .valeur(new IdentifiantValeur(valeur.identifiant()));
    }

    private EntreeDuDictionnaire documentee(ContexteAutorisation contexte, Valeur valeur) {
        ValeurDeReferentiel documentee = documentable(contexte, valeur);
        return depot.entree(contexte.etablissement(), documentee.id()).orElseThrow(() -> new RegleMetierViolee("refus.application.dictionnaire.definissez-avant-lui-donner-correspondances",
                "Définissez « {{documentee}} » avant de lui donner des correspondances.",
                ParametreDeRefus.texte("documentee", String.valueOf(documentee.libelles().francais()))));
    }

    private Function<IdentifiantValeur, VueChoix> choix(ContexteAutorisation contexte, String type) {
        Referentiel referentiel = referentiels.referentiel(contexte.etablissement(), type);
        return id -> referentiel.valeurs().stream().filter(valeur -> valeur.id().equals(id)).findFirst()
                .map(valeur -> new VueChoix(id.valeur().toString(), valeur.code(), valeur.libelles().francais()))
                .orElse(new VueChoix(id.valeur().toString(), "", "Valeur retirée"));
    }

    private static VueFiche fiche(String type, ValeurDeReferentiel valeur, Optional<EntreeDuDictionnaire> entree,
                                  Function<IdentifiantValeur, VueChoix> unites,
                                  Function<IdentifiantValeur, VueChoix> nomenclatures, LocalDate aujourdHui) {
        EntreeDuDictionnaire.Definition definition = entree.map(EntreeDuDictionnaire::definition).orElse(null);
        List<VueCorrespondance> correspondances = entree.map(EntreeDuDictionnaire::correspondances).orElse(List.of())
                .stream().map(c -> new VueCorrespondance(c.identifiant().toString(), nomenclatures.apply(c.nomenclature()),
                        c.code(), c.libelle(), c.validite().du(), c.validite().au(), c.couvre(aujourdHui),
                        c.estRetiree()))
                .toList();
        return new VueFiche(type, valeur.id().valeur().toString(), valeur.code(), valeur.libelles().francais(),
                valeur.active(), valeur.codeExterne(), definition == null ? null : definition.texte(),
                definition == null ? null : definition.uniteEventuelle().map(unites).orElse(null),
                definition == null ? null : definition.dureeNormeeMinutes(),
                definition == null ? null : definition.validite().du(),
                definition == null ? null : definition.validite().au(), correspondances);
    }

    private Instant maintenant(ContexteAutorisation contexte) {
        return calendrier.horlogeDe(contexte.etablissement()).instant();
    }

    private static UUID cle(String identifiant, String quoi) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.dictionnaire.introuvable",
                    "{{quoi}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
