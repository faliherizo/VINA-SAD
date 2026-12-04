package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.ControleurDesAssignations.Placement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueApercu;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueElement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueTransfert;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Transférer la charge d'un intervenant à un autre (critères 2.7, 5.5 et 5.12 du Devis, ADR-0044) : le
 * suivi d'un usager, ou toute la charge d'un intervenant qui part — interventions planifiées à venir
 * (rendez-vous compris), tâches ouvertes, demandes de services confiées —, à compter d'une date d'effet,
 * avec un motif du référentiel.
 *
 * <p>L'<strong>aperçu</strong> dit tout ce qui passera et ce qui restera en place, avec la raison et les
 * avertissements des contrôles (critère 5.3), sans rien écrire. L'<strong>exécution</strong> refait le
 * même calcul et l'écrit en une transaction : chaque élément passe par le geste de son module, qui en
 * garde l'historique, et le transfert garde son rapport. Les plans d'intervention dont un élément actif est confié
 * à l'intervenant qui part, et l'épisode de suivi de l'usager dont on transfère le suivi, passent eux aussi, par
 * l'adaptateur de leur module (ADR-0058).
 *
 * <p>Un transfert <strong>temporaire</strong> (US-584, ADR-0186) couvre la période d'une absence : il ne déplace que
 * les occurrences jusqu'à son dernier jour. Au retour de l'intervenant, le pilotage le <strong>rend</strong> : un
 * transfert inverse, qui ne déplace que ce que le transfert temporaire avait fait passer et que l'intervenant qui l'a
 * reçu porte encore — ni sa propre charge, ni ce qui a été fait entre-temps.
 */
public class TransfererLaCharge {

    /** Horizon d'un an : celui des séries récurrentes (ADR-0040). */
    static final int JOURS_D_HORIZON = 366;
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final AccesALaPlanification acces;
    private final ControleurDesAssignations controleur;
    private final SourcesDeLaContinuite continuite;

    public TransfererLaCharge(SourcesDeLaPlanification sources, SourcesDeLaContinuite continuite) {
        this.acces = new AccesALaPlanification(sources);
        this.controleur = new ControleurDesAssignations(acces);
        this.continuite = continuite;
    }

    /**
     * Un transfert : de qui, à qui, pour quel usager (aucun : en bloc), à compter de quand, pourquoi; le
     * motif d'acceptation accepte les avertissements des remplacements, s'il y en a.
     *
     * @param derogation vrai si la personne demande de lever les conflits bloquants (US-585) : les occurrences qu'ils
     *                   bloquent passent alors avec les autres, au lieu de rester en place
     */
    public record CommandeTransfert(String sortant, String entrant, UUID usager, LocalDate dateDEffet, UUID motif,
                                    String precision, String motifDAcceptation, LocalDate jusquAu,
                                    boolean derogation) {

        /** Un transfert sans dérogation. */
        public CommandeTransfert(String sortant, String entrant, UUID usager, LocalDate dateDEffet, UUID motif,
                                 String precision, String motifDAcceptation, LocalDate jusquAu) {
            this(sortant, entrant, usager, dateDEffet, motif, precision, motifDAcceptation, jusquAu, false);
        }
    }

    /**
     * Le retour d'un transfert temporaire : pourquoi, le motif qui accepte ses avertissements s'il y en a, et la
     * dérogation aux conflits bloquants si la personne la demande (US-585).
     */
    public record CommandeRetour(UUID motif, String precision, String motifDAcceptation, boolean derogation) {

        /** Un retour sans dérogation. */
        public CommandeRetour(UUID motif, String precision, String motifDAcceptation) {
            this(motif, precision, motifDAcceptation, false);
        }
    }

    /**
     * Ce que le transfert déplacerait, calculé une fois pour l'aperçu comme pour l'exécution.
     *
     * @param derogation vrai si la dérogation est demandée : une occurrence bloquée passe, ses conflits à trancher
     */
    private record Calcul(PerimetreDuTransfert perimetre, MotifDeChangement motif,
                          Map<OccurrenceDIntervention, Optional<List<Conflit>>> occurrences,
                          List<ElementDeCharge> elements,
                          List<ChargeDUnAutreModule> offertes, List<String> nonOffertes, LectureDeLAgenda lecture,
                          boolean derogation) {

        /**
         * Les conflits des occurrences qui passeront, à trancher; sans dérogation, une occurrence bloquée reste en
         * place et ne compte pas. Une occurrence écartée reste toujours en place.
         */
        List<Conflit> conflitsATrancher() {
            return occurrences.values().stream().flatMap(Optional::stream)
                    .filter(conflits -> derogation || conflits.stream().noneMatch(Conflit::estBloquant))
                    .flatMap(List::stream).toList();
        }

        /** Vrai si une occurrence contrôlée est bloquée : une dérogation la ferait passer (US-585). */
        boolean aDesBlocages() {
            return occurrences.values().stream().flatMap(Optional::stream).flatMap(List::stream)
                    .anyMatch(Conflit::estBloquant);
        }
    }

    @Journalise(ActeJournalise.APERCEVOIR_UN_TRANSFERT)
    public VueApercu apercu(ContexteAutorisation contexte, CommandeTransfert commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        Calcul calcul = calculer(contexte, commande);
        List<VueElement> elements = calcul.elements().stream().map(element -> vue(calcul, element)).toList();
        PerimetreDuTransfert perimetre = calcul.perimetre();
        return new VueApercu(perimetre.sortant(), perimetre.entrant(),
                perimetre.usager().map(IdentifiantUsager::toString).orElse(null), perimetre.dateDEffet().toString(),
                perimetre.estEnBloc(), elements, elements.stream().filter(VueElement::transferable).count(),
                elements.stream().filter(element -> !element.transferable()).count(), calcul.conflitsATrancher().size(),
                calcul.nonOffertes(), perimetre.jusquAu().map(LocalDate::toString).orElse(null),
                calcul.aDesBlocages() && AccesALaPlanification.peutDeroger(contexte));
    }

    @Journalise(ActeJournalise.TRANSFERER_UNE_CHARGE)
    public VueTransfert transferer(ContexteAutorisation contexte, CommandeTransfert commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        return continuite.transaction().executer(() -> {
            Calcul calcul = calculer(contexte, commande);
            AssignerLesIntervenants.trancher(acces, contexte, calcul.conflitsATrancher(),
                    AssignerLesIntervenants.acceptation(contexte, commande.motifDAcceptation(), commande.derogation()));
            return executer(contexte, calcul, commande.motifDAcceptation(), Optional.empty());
        });
    }

    /**
     * Rendre un transfert temporaire à l'intervenant de retour (US-584) : à compter d'aujourd'hui, ce que le transfert
     * avait fait passer et que l'intervenant qui l'a reçu porte encore revient, par les mêmes gestes et les mêmes
     * contrôles qu'un transfert. Un transfert temporaire se rend une fois.
     */
    @Journalise(ActeJournalise.RENDRE_UNE_CHARGE)
    public VueTransfert rendre(ContexteAutorisation contexte, String transfert, CommandeRetour commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.planification.retour-transfert-motif",
                    "Le retour d'un transfert a un motif.");
        }
        return continuite.transaction().executer(() -> {
            TransfertDeCharge origine = continuite.depot().transfert(contexte,
                    AccesALaPlanification.cle(transfert, "Transfert")).orElseThrow(() -> new RessourceIntrouvable(
                    "refus.application.planification.transfert-introuvable", "Transfert introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(transfert))));
            Set<UUID> aRendre = origine.aRendre();
            if (continuite.depot().rendus(contexte).contains(origine.identifiant())) {
                throw new RegleMetierViolee("refus.application.planification.transfert-temporaire-deja-rendu",
                        "Ce transfert temporaire est déjà rendu.");
            }
            PerimetreDuTransfert retour = origine.perimetre().retour(acces.aujourdHui(contexte));
            Calcul calcul = calculer(contexte, couvert(contexte, retour), motif(contexte, commande.motif(),
                    commande.precision()), aRendre::contains, commande.derogation());
            AssignerLesIntervenants.trancher(acces, contexte, calcul.conflitsATrancher(),
                    AssignerLesIntervenants.acceptation(contexte, commande.motifDAcceptation(), commande.derogation()));
            return executer(contexte, calcul, commande.motifDAcceptation(), Optional.of(origine.identifiant()));
        });
    }

    /** Écrit le transfert calculé : chaque élément par le geste de son module, puis le rapport. */
    private VueTransfert executer(ContexteAutorisation contexte, Calcul calcul, String motifDAcceptation,
                                  Optional<UUID> retourDe) {
        Geste geste = new Geste(contexte.identifiantUtilisateur(), acces.horloge(contexte).instant());
        TransfertDeCharge transfert = new TransfertDeCharge(acces.nouvelIdentifiant(), contexte.etablissement(),
                calcul.perimetre(), calcul.motif(), Optional.ofNullable(motifDAcceptation), geste, calcul.elements(),
                retourDe);
        remplacer(contexte, calcul, transfert);
        String motifEnClair = motifEnClair(contexte, calcul.motif());
        for (ChargeDUnAutreModule source : calcul.offertes()) {
            calcul.elements().stream().filter(ElementDeCharge::estTransferable)
                    .filter(element -> element.nature() == source.nature())
                    .forEach(element -> source.transferer(contexte, element, calcul.perimetre(), motifEnClair));
        }
        continuite.depot().transferer(transfert);
        return vue(contexte, transfert, calcul.lecture(), Set.of());
    }

    /** Les transferts, du plus récent au plus ancien; ceux qui ont touché l'usager s'il est nommé. */
    @Journalise(ActeJournalise.CONSULTER_LES_TRANSFERTS)
    public List<VueTransfert> transferts(ContexteAutorisation contexte, UUID usager) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        Optional<IdentifiantUsager> vise = Optional.ofNullable(usager).map(IdentifiantUsager::new);
        vise.ifPresent(lui -> acces.exigerLUsager(contexte, lui, AccesALaPlanification.CONTINUITE));
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of());
        Set<UUID> rendus = continuite.depot().rendus(contexte);
        return continuite.depot().transferts(contexte, vise).stream()
                .map(transfert -> vue(contexte, transfert, lecture, rendus)).toList();
    }

    private Calcul calculer(ContexteAutorisation contexte, CommandeTransfert commande) {
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.planification.transfert-nomme-intervenant-part-celui-recoit",
                    "Un transfert nomme l'intervenant qui part et celui qui reçoit.");
        }
        Optional<IdentifiantUsager> usager = Optional.ofNullable(commande.usager()).map(IdentifiantUsager::new);
        PerimetreDuTransfert perimetre = couvert(contexte, new PerimetreDuTransfert(
                acces.intervenantCouvert(contexte, commande.sortant(), AccesALaPlanification.CONTINUITE),
                acces.intervenantCouvert(contexte, commande.entrant(), AccesALaPlanification.CONTINUITE), usager,
                commande.dateDEffet(), Optional.ofNullable(commande.jusquAu())));
        return calculer(contexte, perimetre, motif(contexte, commande.motif(), commande.precision()), element -> true,
                commande.derogation());
    }

    /** Le périmètre, à venir, sur des intervenants et un usager que la portée couvre. */
    private PerimetreDuTransfert couvert(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
        acces.intervenantCouvert(contexte, perimetre.sortant(), AccesALaPlanification.CONTINUITE);
        acces.intervenantCouvert(contexte, perimetre.entrant(), AccesALaPlanification.CONTINUITE);
        perimetre.usager().ifPresent(vise -> acces.exigerLUsager(contexte, vise, AccesALaPlanification.CONTINUITE));
        perimetre.exigerAVenir(acces.aujourdHui(contexte));
        return perimetre;
    }

    private MotifDeChangement motif(ContexteAutorisation contexte, UUID motif, String precision) {
        return MotifDeChangement.de(acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, motif).id(), precision);
    }

    /**
     * Ce que le périmètre déplacerait; {@code retenu} écarte d'avance ce qu'un retour n'a pas à rendre — la charge
     * propre de l'intervenant qui avait reçu. La dérogation demandée laisse passer les occurrences bloquées.
     */
    private Calcul calculer(ContexteAutorisation contexte, PerimetreDuTransfert perimetre, MotifDeChangement motif,
                            Predicate<UUID> retenu, boolean derogation) {
        Map<OccurrenceDIntervention, Optional<List<Conflit>>> occurrences = occurrences(contexte, perimetre);
        occurrences.keySet().removeIf(occurrence -> !retenu.test(occurrence.identifiant()));
        List<ElementDeCharge> elements = new ArrayList<>();
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.copyOf(occurrences.keySet()));
        occurrences.forEach((occurrence, conflits) -> elements.add(element(lecture, occurrence, conflits,
                derogation)));
        List<ChargeDUnAutreModule> offertes = new ArrayList<>();
        List<String> nonOffertes = new ArrayList<>();
        for (ChargeDUnAutreModule source : continuite.autresCharges()) {
            if (source.estOfferte(contexte)) {
                offertes.add(source);
                source.elements(contexte, perimetre).stream()
                        .filter(element -> retenu.test(element.identifiant())).forEach(elements::add);
            } else {
                nonOffertes.add(source.nature().libelle());
            }
        }
        return new Calcul(perimetre, motif, occurrences, List.copyOf(elements), offertes, nonOffertes, lecture,
                derogation);
    }

    /**
     * Les occurrences prévues à venir que le périmètre vise, d'ici un an, chacune avec les conflits de
     * l'intervenant qui reçoit; aucun contrôle pour celle qui reste en place — équipe hors de la portée, ou
     * l'intervenant qui reçoit y figure ou en a été retiré.
     */
    private Map<OccurrenceDIntervention, Optional<List<Conflit>>> occurrences(ContexteAutorisation contexte,
                                                                    PerimetreDuTransfert perimetre) {
        Instant maintenant = acces.horloge(contexte).instant();
        Instant debut = perimetre.dateDEffet().atStartOfDay(acces.fuseau(contexte)).toInstant();
        List<OccurrenceDIntervention> visees = acces.sources().interventions().deParticipants(contexte,
                        Set.of(perimetre.sortant()), new Intervalle(debut, debut.plus(java.time.Duration.ofDays(
                                JOURS_D_HORIZON))))
                .stream().filter(occurrence -> perimetre.vise(occurrence, maintenant))
                .sorted(Comparator.comparing(occurrence -> occurrence.periode().debut())).toList();
        Map<UUID, InterventionPlanifiee> interventions = acces.sources().interventions().interventions(contexte,
                visees.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Map<OccurrenceDIntervention, Optional<List<Conflit>>> resultat = new LinkedHashMap<>();
        for (OccurrenceDIntervention occurrence : visees) {
            resultat.put(occurrence, controler(contexte, occurrence, perimetre,
                    interventions.get(occurrence.intervention())));
        }
        return resultat;
    }

    private Optional<List<Conflit>> controler(ContexteAutorisation contexte, OccurrenceDIntervention occurrence,
                                              PerimetreDuTransfert perimetre, InterventionPlanifiee intervention) {
        String entrant = perimetre.entrant();
        try {
            acces.exigerLEquipeCouverte(contexte, occurrence.equipe(), AccesALaPlanification.CONTINUITE);
        } catch (AccesRefuse horsPortee) {
            return Optional.empty();
        }
        if (occurrence.intervenants().contains(entrant)
                || occurrence.retraits().stream().anyMatch(retrait -> retrait.intervenant().equals(entrant))) {
            return Optional.empty();
        }
        // L'intervenant qui reçoit prend la place de celui qui part : l'effectif de l'occurrence ne change pas.
        Placement placement = Placement.enRemplacement(occurrence, entrant, perimetre.sortant());
        return Optional.of(controleur.controler(contexte, List.of(placement),
                intervention.caracteristiques().competencesRequises()).values().iterator().next());
    }

    private ElementDeCharge element(LectureDeLAgenda lecture, OccurrenceDIntervention occurrence,
                                    Optional<List<Conflit>> controle, boolean derogation) {
        var vue = lecture.vue(occurrence);
        String libelle = "%s — %s, %s %s".formatted(vue.mode().libelle(), vue.service().libelle(), vue.jour(),
                vue.debut());
        ElementDeCharge element = new ElementDeCharge(NatureDeCharge.OCCURRENCE, occurrence.identifiant(),
                occurrence.usager(), libelle, Optional.empty());
        if (controle.isEmpty()) {
            return element.empeche("Hors de vos équipes, ou l'intervenant qui reçoit y figure déjà : à revoir à "
                    + "l'agenda.");
        }
        if (derogation) {
            return element;
        }
        return controle.get().stream().filter(Conflit::estBloquant).findFirst()
                .map(bloquant -> element.empeche(lecture.libelle(bloquant))).orElse(element);
    }

    /** Chaque occurrence transférable : l'intervenant qui part en est retiré, celui qui reçoit y est assigné. */
    private void remplacer(ContexteAutorisation contexte, Calcul calcul, TransfertDeCharge transfert) {
        PerimetreDuTransfert perimetre = calcul.perimetre();
        Geste geste = transfert.geste();
        Set<UUID> transferables = transfert.elements().stream()
                .filter(element -> element.nature() == NatureDeCharge.OCCURRENCE && element.estTransferable())
                .map(ElementDeCharge::identifiant).collect(Collectors.toSet());
        calcul.occurrences().forEach((occurrence, controle) -> {
            if (!transferables.contains(occurrence.identifiant())) {
                return;
            }
            List<Conflit> conflits = controle.orElseThrow();
            acces.sources().interventions().enregistrer(occurrence.remplacer(new Retrait(perimetre.sortant(),
                    perimetre.entrant(), calcul.motif(), geste.par(), geste.le(),
                    Optional.of(transfert.identifiant())), new Participant(perimetre.entrant(), geste.par(), geste.le(),
                    transfert.motifDAcceptation().orElse(null), conflits)));
        });
    }

    private String motifEnClair(ContexteAutorisation contexte, MotifDeChangement motif) {
        String libelle = motifs(contexte).valeur(motif.motif()).libelles().francais();
        return motif.precision().map(precision -> libelle + " — " + precision).orElse(libelle);
    }

    private Referentiel motifs(ContexteAutorisation contexte) {
        return acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT);
    }

    private VueElement vue(Calcul calcul, ElementDeCharge element) {
        List<Conflit> conflits = calcul.occurrences().entrySet().stream()
                .filter(entree -> entree.getKey().identifiant().equals(element.identifiant()))
                .findFirst().flatMap(Map.Entry::getValue).filter(siens -> element.estTransferable())
                .orElse(List.of());
        return vueElement(element, conflits.stream().map(calcul.lecture()::vueConflit).toList());
    }

    private static VueElement vueElement(ElementDeCharge element, List<VuesDeLaPlanification.VueConflit> conflits) {
        return new VueElement(element.nature().name(), element.nature().libelle(), element.identifiant().toString(),
                element.usager().map(IdentifiantUsager::toString).orElse(null), element.libelle(),
                element.estTransferable(), element.empechement().orElse(null), conflits);
    }

    private VueTransfert vue(ContexteAutorisation contexte, TransfertDeCharge transfert, LectureDeLAgenda lecture,
                             Set<UUID> rendus) {
        Referentiel motifs = motifs(contexte);
        var valeur = motifs.valeur(transfert.motif().motif());
        LocalDateTime le = LocalDateTime.ofInstant(transfert.geste().le(), lecture.fuseau());
        PerimetreDuTransfert perimetre = transfert.perimetre();
        return new VueTransfert(transfert.identifiant().toString(), perimetre.sortant(), perimetre.entrant(),
                perimetre.usager().map(IdentifiantUsager::toString).orElse(null), perimetre.dateDEffet().toString(),
                perimetre.estEnBloc(), new VueChoix(transfert.motif().motif().valeur().toString(), valeur.code(),
                valeur.libelles().francais()), transfert.motif().precision().orElse(null),
                transfert.motifDAcceptation().orElse(null), transfert.geste().par(),
                le.toLocalDate() + " " + HEURE.format(le), transfert.transferes(), transfert.laissesEnPlace(),
                transfert.elements().stream().map(element -> vueElement(element, List.of())).toList(),
                perimetre.jusquAu().map(LocalDate::toString).orElse(null),
                transfert.retourDe().map(UUID::toString).orElse(null), rendus.contains(transfert.identifiant()));
    }
}
