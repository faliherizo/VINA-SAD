package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les partenaires nommés aux plans d'un usager, leurs accès en lecture et leurs lectures, dans la chronologie du
 * dossier, sous la rubrique des plans d'intervention (addenda 1, Q18; ADR-0178) : l'écran les date avec les versions
 * du plan, et l'export complet du dossier (ADR-0130) les emporte — retraits compris. Sous les droits de la lecture
 * des plans : sans eux, la rubrique est vide.
 */
public class PartenairesDesPlansAuDossier implements SourceDeLaChronologie {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.PLAN_D_INTERVENTION;
    private static final Map<PorteeDeLaLecture, String> PORTEES = Map.of(
            PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, "les éléments qui le concernent",
            PorteeDeLaLecture.PLAN_COMPLET, "le plan complet");

    private final AccesAuxPartenaires acces;
    private final DepotPlansPartages depot;
    private final PlansPourLesPartenaires plans;

    public PartenairesDesPlansAuDossier(SourcesDesPartenaires sources, DepotPlansPartages depot,
                                        PlansPourLesPartenaires plans) {
        this.acces = new AccesAuxPartenaires(sources);
        this.depot = depot;
        this.plans = plans;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("partenaires");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return plans.plansLisibles(contexte, usager);
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (!estLisible(contexte, usager)) {
            return List.of();
        }
        DepotPlansPartages.DeLUsager lus = depot.deLUsager(contexte, usager);
        Map<UUID, String> partenaires = acces.sources().partenaires().partenaires(contexte).stream()
                .collect(Collectors.toMap(Partenaire::identifiant, partenaire -> partenaire.fiche().nom()));
        Map<UUID, String> titres = new HashMap<>();
        Function<PlanVise, String> titre = vise -> titres.computeIfAbsent(vise.plan(), plan -> plans
                .decrit(contexte, usager, plan).map(PlansPourLesPartenaires.PlanDecrit::titre)
                .orElse("Plan d'intervention"));
        Map<UUID, AccesAuPlan> accesParIdentifiant = lus.acces().stream()
                .collect(Collectors.toMap(AccesAuPlan::identifiant, Function.identity()));
        List<ElementDeChronologie> elements = new ArrayList<>();
        for (PartenaireAuPlan nomination : lus.nominations()) {
            String nom = partenaires.getOrDefault(nomination.partenaire(), "Partenaire retiré du répertoire");
            elements.add(element(nomination.identifiant() + ":nomination", titre.apply(nomination.vise()),
                    "Partenaire nommé au plan : %s — %s".formatted(nom, nomination.engagement().role()),
                    nomination.nomination().par(), nomination.nomination().le()));
            nomination.retrait().ifPresent(retrait -> elements.add(retrait(nomination.identifiant(),
                    titre.apply(nomination.vise()), "Partenaire retiré du plan : " + nom, retrait)));
        }
        for (AccesAuPlan ouvert : lus.acces()) {
            String nom = partenaires.getOrDefault(ouvert.partenaire(), "Partenaire retiré du répertoire");
            elements.add(element(ouvert.identifiant() + ":acces", titre.apply(ouvert.vise()),
                    "Accès en lecture seule ouvert à %s jusqu'au %s : %s".formatted(nom, ouvert.lecture().jusquAu(),
                            PORTEES.get(ouvert.lecture().portee())), ouvert.accord().par(), ouvert.accord().le()));
            ouvert.retrait().ifPresent(retrait -> elements.add(retrait(ouvert.identifiant(),
                    titre.apply(ouvert.vise()), "Accès au plan retiré à " + nom, retrait)));
        }
        for (ConsultationDuPlanPartage lue : lus.consultations()) {
            String nom = Optional.ofNullable(accesParIdentifiant.get(lue.acces()))
                    .map(ouvert -> partenaires.getOrDefault(ouvert.partenaire(), "Partenaire retiré du répertoire"))
                    .orElse("Partenaire");
            elements.add(element(lue.identifiant() + ":lecture", titre.apply(lue.vise()),
                    "Plan lu au portail par %s (%s), version %d".formatted(nom, lue.compte(), lue.version()),
                    lue.compte(), lue.le()));
        }
        return List.copyOf(elements);
    }

    private static ElementDeChronologie retrait(UUID identifiant, String titre, String objet, RetraitAuPlan retrait) {
        return element(identifiant + ":retrait", titre, objet + " — motif : " + retrait.motif(), retrait.par(),
                retrait.le());
    }

    private static ElementDeChronologie element(String cle, String titre, String detail, String auteur, Instant le) {
        return ElementDeChronologie.de(new ElementDeChronologie.Reference(cle, RUBRIQUE),
                new ElementDeChronologie.Contenu(titre + " — partenaires", detail),
                new ElementDeChronologie.Imputation(auteur, Optional.empty(), le, le));
    }
}
