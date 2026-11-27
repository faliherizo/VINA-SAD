package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.RegistresDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Traduit ce qu'une personne a saisi en contenu de version : chaque élément reçoit sa clé (nouvelle,
 * ou celle de la version précédente qu'il prolonge), chaque responsable est vérifié dans
 * l'établissement, chaque lien à un problème est vérifié au dossier de l'usager.
 */
public final class SaisieDesPlans {

    private final AccesAuxPlans acces;
    private final RedigerLesPlansDIntervention.Annuaires annuaires;
    private final Supplier<UUID> identifiants;

    /**
     * Le contenu saisi d'une version : date d'entrée en vigueur, motif de la révision, éléments, et inscriptions dans
     * les rubriques en registre du gabarit (ADR-0142).
     */
    public record Contenu(LocalDate enVigueurLe, String motif, List<SaisieDElement> elements,
                          List<SaisieDInscription> inscriptions) {

        /** Un contenu fait de ses seuls éléments. */
        public Contenu(LocalDate enVigueurLe, String motif, List<SaisieDElement> elements) {
            this(enVigueurLe, motif, elements, List.of());
        }
    }

    /**
     * Une inscription saisie dans une rubrique en registre. {@code cle} est {@code null} pour une inscription
     * nouvelle, qui reçoit le numéro suivant de sa rubrique; sinon, celle de l'inscription de la version précédente
     * qu'elle prolonge, dont elle garde le numéro.
     *
     * @param closeLe  date de la clôture (résolu, satisfait, cessé), ou {@code null}
     * @param closePar initiales de qui a clos, avec {@code closeLe}
     */
    public record SaisieDInscription(UUID cle, String section, LocalDate inscriteLe, String initiales,
                                     Map<String, String> valeurs, LocalDate closeLe, String closePar) {
    }

    /**
     * Un élément saisi. {@code cle} est {@code null} pour un élément nouveau, ou celle de l'élément de la
     * version précédente qu'il prolonge.
     */
    public record SaisieDElement(UUID cle, SaisieDIntention intention, List<SaisieDeResponsable> responsables,
                                 SaisieDeSuivi suivi) {
    }

    public record SaisieDIntention(String problematique, UUID problemeDeSante, String objectif, String moyens) {
    }

    public record SaisieDeSuivi(LocalDate echeance, String resultatAttendu, String resultatAtteint,
                                EtatDeLElement etat, String motifDeCessation) {
    }

    /**
     * @param reference identifiant de connexion d'un intervenant ou identifiant d'une équipe; ignoré pour un
     *                  partenaire
     * @param libelle   nom d'un partenaire; ignoré pour un intervenant ou une équipe, dont le nom se lit
     */
    public record SaisieDeResponsable(Responsable.Nature nature, String reference, String libelle) {
    }

    SaisieDesPlans(AccesAuxPlans acces, RedigerLesPlansDIntervention.Annuaires annuaires,
                   Supplier<UUID> identifiants) {
        this.acces = acces;
        this.annuaires = annuaires;
        this.identifiants = identifiants;
    }

    RedigerLesPlansDIntervention.Annuaires annuaires() {
        return annuaires;
    }

    /** Le contenu de la version, la version précédente servant de référence s'il y en a une. */
    PlanDIntervention.Contenu contenu(ContexteAutorisation contexte, IdentifiantUsager usager,
                                      Optional<VersionDuPlan> precedente, Contenu saisi) {
        if (saisi == null || (saisi.elements() == null && saisi.inscriptions() == null)) {
            throw new RegleMetierViolee("refus.application.plan.plan-porte-moins-problematique-avec-son-objectif",
                    "Un plan porte au moins une problématique, avec son objectif et ses moyens.");
        }
        List<SaisieDElement> saisis = Objects.requireNonNullElse(saisi.elements(), List.of());
        Map<UUID, String> problemes = saisis.stream()
                .anyMatch(element -> element != null && element.intention() != null
                        && element.intention().problemeDeSante() != null)
                ? acces.libellesDesProblemes(contexte, usager) : Map.of();
        List<ElementDuPlan> elements = saisis.stream()
                .map(element -> element(contexte, precedente, problemes, element))
                .toList();
        return new PlanDIntervention.Contenu(saisi.enVigueurLe(), saisi.motif(), elements,
                inscriptions(precedente, Objects.requireNonNullElse(saisi.inscriptions(), List.of())));
    }

    /**
     * Les inscriptions de la version : une inscription prolongée garde la clé, la rubrique et le numéro de la
     * précédente — le domaine vérifie qu'elle n'en réécrit rien d'autre; une nouvelle reçoit une clé et le numéro
     * qui suit le dernier de sa rubrique — la numérotation ne se saisit pas.
     */
    private List<EntreeDeRegistre> inscriptions(Optional<VersionDuPlan> precedente, List<SaisieDInscription> saisies) {
        RegistresDeLaVersion anterieurs = precedente.map(VersionDuPlan::registres).orElse(RegistresDeLaVersion.AUCUN);
        Map<String, Integer> derniers = new HashMap<>();
        List<EntreeDeRegistre> entrees = new ArrayList<>();
        for (SaisieDInscription saisie : saisies) {
            if (saisie == null) {
                throw new RegleMetierViolee("refus.application.plan.inscription-saisie-vide",
                        "Chaque inscription dit sa rubrique, sa date et ses initiales.");
            }
            entrees.add(inscription(saisie, anterieurs, derniers));
        }
        return List.copyOf(entrees);
    }

    private EntreeDeRegistre inscription(SaisieDInscription saisie, RegistresDeLaVersion anterieurs,
                                         Map<String, Integer> derniers) {
        Optional<EntreeDeRegistre.Visa> cloture = Optional.ofNullable(saisie.closeLe())
                .map(le -> new EntreeDeRegistre.Visa(le, saisie.closePar()));
        EntreeDeRegistre.Visa inscription = new EntreeDeRegistre.Visa(saisie.inscriteLe(), saisie.initiales());
        if (saisie.cle() == null) {
            int numero = derniers.merge(saisie.section(), anterieurs.dernierNumero(saisie.section()) + 1,
                    (dernier, suivant) -> dernier + 1);
            return new EntreeDeRegistre(identifiants.get(), saisie.section(), numero, inscription, saisie.valeurs(),
                    cloture);
        }
        EntreeDeRegistre anterieure = anterieurs.entree(saisie.cle()).orElseThrow(() -> new RegleMetierViolee(
                "refus.application.plan.inscription-absente-version-precedente",
                "Cette inscription ne figure pas dans la version précédente du plan : une inscription "
                + "nouvelle s'ajoute sans clé."));
        return new EntreeDeRegistre(anterieure.cle(), anterieure.section(), anterieure.numero(), inscription,
                saisie.valeurs(), cloture);
    }

    private ElementDuPlan element(ContexteAutorisation contexte, Optional<VersionDuPlan> precedente,
                                  Map<UUID, String> problemes, SaisieDElement saisi) {
        if (saisi == null || saisi.intention() == null || saisi.suivi() == null) {
            throw new RegleMetierViolee("refus.application.plan.chaque-element-plan-dit-sa-problematique-son",
                    "Chaque élément du plan dit sa problématique, son objectif, ses moyens et son état.");
        }
        UUID cle = cle(precedente, saisi.cle());
        SaisieDIntention intention = saisi.intention();
        if (intention.problemeDeSante() != null && !problemes.containsKey(intention.problemeDeSante())) {
            throw new RegleMetierViolee("refus.application.plan.probleme-sante-vise-figure-dossier-usager",
                    "Le problème de santé visé ne figure pas au dossier de cet usager.");
        }
        SaisieDeSuivi suivi = saisi.suivi();
        List<Responsable> responsables = Objects.requireNonNullElse(saisi.responsables(), List.<SaisieDeResponsable>of())
                .stream().map(responsable -> responsable(contexte, precedente, responsable)).toList();
        return new ElementDuPlan(cle,
                new ElementDuPlan.Intention(intention.problematique(), Optional.ofNullable(intention.problemeDeSante()),
                        intention.objectif(), intention.moyens()),
                responsables,
                new ElementDuPlan.Suivi(Optional.ofNullable(suivi.echeance()),
                        new ElementDuPlan.Resultats(Optional.ofNullable(suivi.resultatAttendu()),
                                Optional.ofNullable(suivi.resultatAtteint())),
                        suivi.etat(), Optional.ofNullable(suivi.motifDeCessation())));
    }

    /** Un élément nouveau reçoit une clé; un élément prolongé garde la sienne, qui doit exister. */
    private UUID cle(Optional<VersionDuPlan> precedente, UUID saisie) {
        if (saisie == null) {
            return identifiants.get();
        }
        if (precedente.flatMap(version -> version.element(saisie)).isEmpty()) {
            throw new RegleMetierViolee("refus.application.plan.element-figure-version-precedente-plan-element",
                    "Cet élément ne figure pas dans la version précédente du plan : "
                    + "un élément nouveau s'ajoute sans clé.");
        }
        return saisie;
    }

    private Responsable responsable(ContexteAutorisation contexte, Optional<VersionDuPlan> precedente,
                                    SaisieDeResponsable saisi) {
        if (saisi == null || saisi.nature() == null) {
            throw new RegleMetierViolee("refus.application.plan.indiquez-agit-intervenant-equipe-partenaire",
                    "Indiquez s'il s'agit d'un intervenant, d'une équipe ou d'un partenaire.");
        }
        if (saisi.nature() == Responsable.Nature.PARTENAIRE) {
            return Responsable.partenaire(saisi.libelle());
        }
        Optional<Responsable> reconduit = precedente.stream()
                .flatMap(version -> version.elements().stream())
                .flatMap(element -> element.responsables().stream())
                .filter(responsable -> responsable.nature() == saisi.nature()
                        && responsable.reference().equals(saisi.reference()))
                .findFirst();
        if (reconduit.isPresent()) {
            return reconduit.get();
        }
        return saisi.nature() == Responsable.Nature.EQUIPE ? equipe(contexte, saisi.reference())
                : intervenant(contexte, saisi.reference());
    }

    private Responsable equipe(ContexteAutorisation contexte, String reference) {
        UUID identifiant = uuid(reference);
        return annuaires.organisation().equipe(contexte, new IdentifiantEquipe(identifiant))
                .filter(equipe -> equipe.estActive() && equipe.etablissement().equals(contexte.etablissement()))
                .map(equipe -> Responsable.equipe(identifiant, equipe.libelle()))
                .orElseThrow(() -> new RegleMetierViolee("refus.application.plan.equipe-existe-plus-active-etablissement",
                        "Cette équipe n'existe pas ou n'est plus active dans "
                        + "l'établissement."));
    }

    /** Le compte actif de l'établissement que la référence désigne, en responsable; refusé sinon. */
    Responsable intervenant(ContexteAutorisation contexte, String reference) {
        Optional<CompteUtilisateur> compte = reference == null ? Optional.empty()
                : annuaires.comptes().parIdentifiantDeConnexion(reference);
        return compte.filter(lu -> lu.estActif() && lu.etablissement().equals(contexte.etablissement()))
                .map(lu -> Responsable.intervenant(lu.identifiant(), lu.nomAffichage()))
                .orElseThrow(() -> new RegleMetierViolee("refus.application.plan.intervenant-compte-actif-etablissement",
                        "Cet intervenant n'a pas de compte actif dans "
                        + "l'établissement."));
    }

    private static UUID uuid(String reference) {
        try {
            return UUID.fromString(Objects.requireNonNullElse(reference, ""));
        } catch (IllegalArgumentException invalide) {
            throw new RegleMetierViolee("refus.application.plan.indiquez-equipe-responsable-son-identifiant",
                    "Indiquez l'équipe responsable par son identifiant.");
        }
    }
}
