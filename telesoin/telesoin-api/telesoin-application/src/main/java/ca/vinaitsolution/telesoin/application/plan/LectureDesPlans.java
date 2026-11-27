package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.Bilan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueChangement;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueComparaison;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueEcart;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueElement;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueIntention;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VuePlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResponsable;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResumeDuPlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueSuivi;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypeDePlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueVersion;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueVersionResumee;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions.Nature;
import ca.vinaitsolution.telesoin.domain.plan.EcartDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Traduit un plan en vues pour une requête : types résolus une fois, libellés des problèmes du dossier
 * lus une fois, et la date du jour au calendrier de l'établissement, qui décide de la version en vigueur.
 */
final class LectureDesPlans {

    private final Function<IdentifiantValeur, TypeDePlan> types;
    private final Function<String, String> professions;
    private final Map<UUID, String> problemes;
    private final LocalDate jour;

    LectureDesPlans(Function<IdentifiantValeur, TypeDePlan> types, Function<String, String> professions,
                    Map<UUID, String> problemes, LocalDate jour) {
        this.types = types;
        this.professions = professions;
        this.problemes = problemes;
        this.jour = jour;
    }

    VueTypeDePlan type(TypeDePlan type) {
        TypeDePlan.Caracteres caracteres = type.caracteres();
        return new VueTypeDePlan(type.id().valeur().toString(), type.libelle(), caracteres.estInterdisciplinaire(),
                caracteres.estIntersectoriel(), caracteres.professionResponsable().map(professions).orElse(null));
    }

    VueResumeDuPlan resume(PlanDIntervention plan) {
        VersionDuPlan premiere = plan.premiere();
        VersionDuPlan derniere = plan.derniere();
        return new VueResumeDuPlan(plan.identifiant().toString(), types.apply(plan.entete().designation().type())
                .libelle(), plan.entete().designation().titre(), premiere.auteur(), premiere.enregistreeA(),
                plan.enVigueurAu(jour).map(VersionDuPlan::numero).orElse(null), derniere.numero(),
                derniere.enregistreeA(), plan.enVigueurAu(jour).orElse(derniere).compte(EtatDeLElement.ACTIF));
    }

    VuePlan plan(PlanDIntervention plan) {
        VersionDuPlan courante = plan.enVigueurAu(jour).orElse(plan.derniere());
        PlanDIntervention.Designation designation = plan.entete().designation();
        return new VuePlan(plan.identifiant().toString(), type(types.apply(designation.type())), designation.titre(),
                designation.demandeDeService().map(VuesDesPlans.VueDemandeDOrigine::illisible).orElse(null),
                plan.enVigueurAu(jour).map(VersionDuPlan::numero).orElse(null),
                plan.versions().reversed().stream().map(version -> resume(plan, version)).toList(),
                version(plan, courante), null);
    }

    VueVersion version(PlanDIntervention plan, VersionDuPlan version) {
        return new VueVersion(resume(plan, version), version.elements().stream().map(this::element).toList(),
                version.registres().entrees().stream().map(VuesDesGabarits.VueInscription::de).toList());
    }

    VueComparaison comparaison(PlanDIntervention plan, int de, int a) {
        ComparaisonDeVersions comparaison = plan.comparer(de, a);
        return new VueComparaison(resume(plan, comparaison.de()), resume(plan, comparaison.a()),
                comparaison.dateDEntreeEnVigueurChangee(),
                comparaison.changements().stream().map(this::changement).toList(),
                comparaison.inscriptions().stream().map(VuesDesGabarits.VueChangementDInscription::de).toList());
    }

    private VueVersionResumee resume(PlanDIntervention plan, VersionDuPlan version) {
        List<ComparaisonDeVersions.Changement> changements = plan.changementsApportesPar(version);
        SituationDeLaVersion situation = plan.situation(version, jour);
        return new VueVersionResumee(version.numero(), version.enVigueurLe(), version.auteur(),
                version.enregistreeA(), version.motif().orElse(null), situation.name(), situation.enClair(),
                new Bilan(compte(changements, Nature.AJOUTE), compte(changements, Nature.MODIFIE),
                        compte(changements, Nature.ATTEINT), compte(changements, Nature.CESSE)));
    }

    private static long compte(List<ComparaisonDeVersions.Changement> changements, Nature nature) {
        return changements.stream().filter(changement -> changement.nature() == nature).count();
    }

    private VueElement element(ElementDuPlan element) {
        ElementDuPlan.Intention intention = element.intention();
        ElementDuPlan.Suivi suivi = element.suivi();
        String probleme = intention.problemeDeSante().map(UUID::toString).orElse(null);
        return new VueElement(element.cle().toString(),
                new VueIntention(intention.problematique(), probleme,
                        intention.problemeDeSante().map(this::libelleDuProbleme).orElse(null),
                        intention.objectif(), intention.moyens()),
                element.responsables().stream().map(LectureDesPlans::responsable).toList(),
                new VueSuivi(suivi.echeance().orElse(null), suivi.resultats().attendu().orElse(null),
                        suivi.resultats().atteint().orElse(null), suivi.etat().name(), suivi.etat().enClair(),
                        suivi.motifDeCessation().orElse(null)));
    }

    private static VueResponsable responsable(Responsable responsable) {
        return new VueResponsable(responsable.nature().name(), responsable.nature().enClair(),
                responsable.reference(), responsable.libelle());
    }

    private VueChangement changement(ComparaisonDeVersions.Changement changement) {
        return new VueChangement(changement.element().toString(), changement.nature().name(),
                changement.nature().enClair(), changement.objectif(),
                changement.ecarts().stream().map(this::ecart).toList());
    }

    /** Le lien à un problème du dossier se dit par son libellé, non par son identifiant. */
    private VueEcart ecart(EcartDeChamp ecart) {
        if (EcartDeChamp.PROBLEME_DE_SANTE.equals(ecart.champ())) {
            return new VueEcart(ecart.champ(), ecart.libelle(), libelleDuProbleme(ecart.avant()),
                    libelleDuProbleme(ecart.apres()));
        }
        return new VueEcart(ecart.champ(), ecart.libelle(), ecart.avant(), ecart.apres());
    }

    private String libelleDuProbleme(String identifiant) {
        return identifiant == null ? null : libelleDuProbleme(UUID.fromString(identifiant));
    }

    private String libelleDuProbleme(UUID identifiant) {
        return problemes.getOrDefault(identifiant, "Problème du dossier");
    }
}
