package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.LectureDesCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ce qui décide qu'un type de plan est proposé à une personne, pour un usager (ADR-0056) :
 *
 * <ul>
 *   <li>la <strong>règle de consignation</strong> du type (critère 4.1) — ses champs d'exercice ouvrent-ils
 *       la rédaction de ce type? — vérifiée à l'ouverture et à chaque révision;</li>
 *   <li>son <strong>ciblage</strong> (critère 4.9) — profession, rôle, service, programme, territoire et
 *       contexte d'intervention —, vérifié à l'ouverture seulement : un plan déjà ouvert se poursuit, et la
 *       pertinence ne retire pas un plan à l'équipe qui le tient.</li>
 * </ul>
 *
 * <p>Sans règle ni ciblage définis, tout type actif est proposé à qui détient la permission de rédiger,
 * comme avant ce lot.
 */
public final class TypesDePlanProposes {

    /** Ni règle, ni ciblage : la permission seule décide, comme avant ADR-0056. */
    public static final TypesDePlanProposes SANS_REGLE = new TypesDePlanProposes(ReglesDeConsignation.AUCUNE,
            etablissement -> List.of(), SituationsDeSaisie.INCONNUE);

    private final ReglesDeConsignation regles;
    private final LectureDesCiblagesDesTypesDePlan ciblages;
    private final SituationsDeSaisie situations;

    /**
     * @param regles     règles de consignation et champs d'exercice de l'établissement (critère 4.1)
     * @param ciblages   ciblages des types de plan (critère 4.9), en lecture seule
     * @param situations lecture de la situation de rédaction, celle des formulaires enrichis (ADR-0032)
     */
    public TypesDePlanProposes(ReglesDeConsignation regles, LectureDesCiblagesDesTypesDePlan ciblages,
                               SituationsDeSaisie situations) {
        this.regles = regles;
        this.ciblages = ciblages;
        this.situations = situations;
    }

    /** Un type examiné : proposé ou non, et pourquoi, en clair. */
    public record Examen(TypeDePlan type, List<String> motifs) {

        public boolean estPropose() {
            return motifs.isEmpty();
        }
    }

    /** Chaque type actif, examiné pour cette personne et cet usager, dans l'ordre reçu. */
    List<Examen> examiner(ContexteAutorisation contexte, IdentifiantUsager usager, String contexteDIntervention,
                          List<TypeDePlan> types) {
        SituationDeSaisie situation = situations.situation(contexte, usager, contexteDIntervention);
        ChampsDExercice champs = regles.champsDe(contexte);
        Function<IdentifiantValeur, CiblageDuTypeDePlan> ciblage = ciblagesDe(contexte);
        return types.stream().map(type -> {
            List<String> motifs = new ArrayList<>();
            if (!regles.regle(contexte.etablissement(), NatureDeConsignation.TYPE_DE_PLAN, reference(type))
                    .estOuverteA(champs)) {
                motifs.add("réservé par l'établissement à d'autres champs d'exercice");
            }
            motifs.addAll(ciblage.apply(type.id()).motifsDeNonApplicabilite(situation));
            return new Examen(type, List.copyOf(motifs));
        }).toList();
    }

    /** À l'ouverture : la règle de consignation du type, puis son ciblage. */
    void exigerALOuverture(ContexteAutorisation contexte, IdentifiantUsager usager, String contexteDIntervention,
                           TypeDePlan type) {
        exigerALaRedaction(contexte, type);
        ciblagesDe(contexte).apply(type.id())
                .exigerApplicableA(situations.situation(contexte, usager, contexteDIntervention));
    }

    /** À chaque version : la règle de consignation du type (critère 4.1). */
    void exigerALaRedaction(ContexteAutorisation contexte, TypeDePlan type) {
        regles.exigerOuverte(contexte, NatureDeConsignation.TYPE_DE_PLAN, reference(type));
    }

    private Function<IdentifiantValeur, CiblageDuTypeDePlan> ciblagesDe(ContexteAutorisation contexte) {
        Map<IdentifiantValeur, CiblageDuTypeDePlan> definis = ciblages.enVigueur(contexte.etablissement()).stream()
                .collect(Collectors.toMap(CiblageDuTypeDePlan::type, Function.identity(), (premier, second) -> second));
        return type -> definis.getOrDefault(type, CiblageDuTypeDePlan.universel(contexte.etablissement(), type));
    }

    private static String reference(TypeDePlan type) {
        return type.id().valeur().toString();
    }
}
