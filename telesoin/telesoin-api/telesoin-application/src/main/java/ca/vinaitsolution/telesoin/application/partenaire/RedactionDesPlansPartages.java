package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueAcces;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueConsultation;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairePossible;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairesDuPlan;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlan;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueReglesDuType;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueRetrait;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rédige, pour l'établissement, les partenaires d'un plan (ADR-0178) : le répertoire et les règles de chaque type sont
 * lus une fois par requête. Un partenaire retiré du répertoire depuis sa nomination se nomme encore : la nomination
 * dit qui s'était engagé.
 */
final class RedactionDesPlansPartages {

    private final AccesAuxPartenaires acces;
    private final DepotPlansPartages depot;

    RedactionDesPlansPartages(AccesAuxPartenaires acces, DepotPlansPartages depot) {
        this.acces = acces;
        this.depot = depot;
    }

    VuePartenairesDuPlan vue(ContexteAutorisation contexte, PlanDecrit plan) {
        RedactionDesPartenaires redaction = new RedactionDesPartenaires(acces, contexte);
        Map<UUID, Partenaire> repertoire = acces.sources().partenaires().partenaires(contexte).stream()
                .filter(partenaire -> partenaire.etablissement().equals(contexte.etablissement()))
                .collect(Collectors.toMap(Partenaire::identifiant, Function.identity()));
        List<PartenaireAuPlan> nominations = depot.nominationsDuPlan(contexte, plan.plan());
        List<AccesAuPlan> ouverts = depot.accesDuPlan(contexte, plan.plan());
        LocalDate aujourdhui = acces.aujourdhui(contexte);
        Map<UUID, UUID> partenaireDeLAcces = ouverts.stream()
                .collect(Collectors.toMap(AccesAuPlan::identifiant, AccesAuPlan::partenaire));
        List<UUID> nommes = nominations.stream().filter(PartenaireAuPlan::estActive).map(PartenaireAuPlan::partenaire)
                .toList();
        return new VuePartenairesDuPlan(
                new VuePlan(plan.plan().toString(), plan.type(), plan.titre(), plan.admetDesPartenaires(),
                        acces.admetLePartage(contexte, plan.usager())),
                nominations.stream().map(nomination -> nomination(contexte, redaction, repertoire, nomination,
                        ouverts.stream().filter(ouvert -> ouvert.nomination().equals(nomination.identifiant()))
                                .map(ouvert -> acces(ouvert, aujourdhui)).toList())).toList(),
                depot.consultationsDuPlan(contexte, plan.plan()).stream()
                        .map(lue -> new VueConsultation(lue.le(), nom(repertoire,
                                partenaireDeLAcces.get(lue.acces())), lue.compte(), lue.version())).toList(),
                plan.admetDesPartenaires() ? repertoire.values().stream().filter(Partenaire::estActif)
                        .filter(partenaire -> !nommes.contains(partenaire.identifiant()))
                        .sorted(java.util.Comparator.comparing(partenaire -> partenaire.fiche().nom()))
                        .map(partenaire -> possible(contexte, redaction, partenaire)).toList() : List.of(),
                AccesAuPlan.DUREE_MAXIMALE_EN_JOURS);
    }

    private VueNomination nomination(ContexteAutorisation contexte, RedactionDesPartenaires redaction,
                                     Map<UUID, Partenaire> repertoire, PartenaireAuPlan nomination,
                                     List<VueAcces> sesAcces) {
        Optional<Partenaire> partenaire = Optional.ofNullable(repertoire.get(nomination.partenaire()));
        return new VueNomination(nomination.identifiant().toString(),
                new VueChoix(nomination.partenaire().toString(), nom(repertoire, nomination.partenaire())),
                partenaire.map(trouve -> redaction.valeur(trouve.fiche().type())).orElse(null),
                nomination.engagement().role(), nomination.engagement().personneRessource().orElse(null),
                nomination.nomination().par(), nomination.nomination().le(), retrait(nomination.retrait()),
                regles(partenaire.map(trouve -> acces.reglesDe(contexte, trouve.fiche().type()))
                        .orElseGet(ReglesDuTypeDePartenaire::fermees)), sesAcces);
    }

    private VuePartenairePossible possible(ContexteAutorisation contexte, RedactionDesPartenaires redaction,
                                           Partenaire partenaire) {
        return new VuePartenairePossible(partenaire.identifiant().toString(), partenaire.fiche().nom(),
                redaction.valeur(partenaire.fiche().type()),
                acces.sources().partenaires().comptes(contexte, partenaire.identifiant()).stream()
                        .filter(CompteDePartenaire::estActif).map(CompteDePartenaire::compte).sorted().toList(),
                regles(acces.reglesDe(contexte, partenaire.fiche().type())));
    }

    private static VueReglesDuType regles(ReglesDuTypeDePartenaire regles) {
        return new VueReglesDuType(regles.ouvre(FonctionDuPortail.PLANS_PARTAGES),
                regles.montre(RenseignementDuDossier.PLAN_COMPLET));
    }

    private static VueAcces acces(AccesAuPlan ouvert, LocalDate aujourdhui) {
        return new VueAcces(ouvert.identifiant().toString(), ouvert.lecture().portee().name(),
                ouvert.lecture().jusquAu(), ouvert.accord().par(), ouvert.accord().le(),
                ouvert.etatAu(aujourdhui).name(), retrait(ouvert.retrait()));
    }

    private static VueRetrait retrait(Optional<RetraitAuPlan> retrait) {
        return retrait.map(lu -> new VueRetrait(lu.par(), lu.le(), lu.motif())).orElse(null);
    }

    private static String nom(Map<UUID, Partenaire> repertoire, UUID partenaire) {
        return Optional.ofNullable(partenaire).map(repertoire::get).map(trouve -> trouve.fiche().nom())
                .orElse("Partenaire retiré du répertoire");
    }
}
