package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Etat;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Ligne;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les heures autorisées en allocation directe (CES/AAD) au dossier de l'usager (addenda 1, Q27 et Q37; critères 7.4 et
 * 8.3; ADR-0174) : les lire, avec leur historique, et en inscrire de nouvelles — sous les droits de la fiche usager
 * (ADR-0026).
 *
 * <p>Seules les heures <em>autorisées</em> sont au dossier : les heures effectuées restent au Centre de traitement du
 * CES/AAD, et ce cas d'utilisation n'en reçoit ni n'en transmet aucune. Une décision nouvelle <em>remplace</em> une
 * autorisation, qui reste à l'historique.
 */
public class GererLesHeuresAutorisees {

    static final String CONSULTER = "usager.fiches.consulter";
    static final String MODIFIER = "usager.fiches.modifier";

    private final DepotUsagers usagers;
    private final DepotAutorisationsDHeures autorisations;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    /** Les sources des heures autorisées. */
    public record Sources(DepotUsagers usagers, DepotAutorisationsDHeures autorisations,
                          ConsulterLesReferentiels referentiels) {
    }

    /** Le calendrier et les identifiants sont injectés pour des essais déterministes. */
    public GererLesHeuresAutorisees(Sources sources, CalendrierDesEtablissements calendrier,
                                    Supplier<UUID> identifiants) {
        this.usagers = sources.usagers();
        this.autorisations = sources.autorisations();
        this.referentiels = sources.referentiels();
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /**
     * Des heures autorisées par une décision.
     *
     * @param service    le service visé (référentiel {@code service-offert})
     * @param besoins    les besoins couverts, en clair, facultatifs
     * @param au         le dernier jour de validité; ouverte si absent
     * @param decideeLe  le jour de la décision
     * @param reference  le numéro de la décision, facultatif
     * @param remplace   l'autorisation que celle-ci remplace, facultative
     */
    public record CommandeAutorisation(BigDecimal heures, Periodicite periodicite, UUID service, String besoins,
                                       LocalDate du, LocalDate au, LocalDate decideeLe, String reference,
                                       UUID remplace) {
    }

    /**
     * Une autorisation de l'historique.
     *
     * @param etat         {@code EN_VIGUEUR}, {@code A_VENIR}, {@code ECHUE} ou {@code REMPLACEE}, aujourd'hui
     * @param remplace     l'autorisation que celle-ci remplace, si c'en est une
     * @param remplaceePar l'autorisation qui l'a remplacée, s'il y en a une
     */
    public record VueAutorisation(String identifiant, BigDecimal heures, Periodicite periodicite, VueChoix service,
                                  String besoins, LocalDate du, LocalDate au, LocalDate decideeLe, String reference,
                                  Etat etat, String remplace, String remplaceePar, String inscritePar,
                                  Instant inscriteLe) {
    }

    /**
     * Les heures autorisées de l'usager.
     *
     * @param enVigueur  celles qui valent aujourd'hui
     * @param historique toutes, la plus récente d'abord, remplacées comprises
     */
    public record VueHeuresAutorisees(String usager, List<VueAutorisation> enVigueur,
                                      List<VueAutorisation> historique) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_HEURES_AUTORISEES)
    public VueHeuresAutorisees consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
        exigerLUsager(contexte, usager);
        return vue(contexte, usager, historique(contexte, usager));
    }

    @Journalise(ActeJournalise.AUTORISER_DES_HEURES)
    public VueHeuresAutorisees autoriser(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         CommandeAutorisation commande) {
        contexte.exigerPermission(MODIFIER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        exigerLUsager(contexte, usager);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.usager.inscrivez-les-heures-autorisees",
                    "Inscrivez les heures autorisées : leur nombre par période, le service visé, la période de validité et la décision.");
        }
        HistoriqueDesAutorisationsDHeures avant = historique(contexte, usager);
        Optional<UUID> remplace = Optional.ofNullable(commande.remplace())
                .map(remplacee -> avant.exigerRemplacable(remplacee).identifiant());
        AutorisationDHeures autorisation = new AutorisationDHeures(identifiants.get(), usager,
                contexte.etablissement(), termes(contexte, commande), decision(contexte, commande), remplace);
        autorisations.autoriser(autorisation);
        return vue(contexte, usager, historique(contexte, usager));
    }

    private AutorisationDHeures.Termes termes(ContexteAutorisation contexte, CommandeAutorisation commande) {
        return new AutorisationDHeures.Termes(
                new AutorisationDHeures.HeuresParPeriode(commande.heures(), commande.periodicite()),
                new AutorisationDHeures.Validite(commande.du(), Optional.ofNullable(commande.au())),
                new AutorisationDHeures.Visee(service(contexte, commande.service()),
                        Optional.ofNullable(commande.besoins())));
    }

    private AutorisationDHeures.Decision decision(ContexteAutorisation contexte, CommandeAutorisation commande) {
        return new AutorisationDHeures.Decision(commande.decideeLe(), Optional.ofNullable(commande.reference()),
                contexte.identifiantUtilisateur(), calendrier.horlogeDe(contexte.etablissement()).instant());
    }

    private HistoriqueDesAutorisationsDHeures historique(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return HistoriqueDesAutorisationsDHeures.de(autorisations.deLUsager(contexte, usager));
    }

    private VueHeuresAutorisees vue(ContexteAutorisation contexte, IdentifiantUsager usager,
                                    HistoriqueDesAutorisationsDHeures historique) {
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        ValeursDeLaFiche services = ValeursDeLaFiche.charger(referentiels, contexte.etablissement(),
                List.of(ReferentielsDeLOrganisation.SERVICE_OFFERT));
        List<VueAutorisation> enVigueur = new ArrayList<>();
        List<VueAutorisation> toutes = new ArrayList<>();
        for (Ligne ligne : historique.lignes()) {
            VueAutorisation vue = vue(ligne, services, aujourdHui);
            toutes.add(vue);
            if (vue.etat() == Etat.EN_VIGUEUR) {
                enVigueur.add(vue);
            }
        }
        return new VueHeuresAutorisees(usager.toString(), List.copyOf(enVigueur), List.copyOf(toutes));
    }

    private static VueAutorisation vue(Ligne ligne, ValeursDeLaFiche services, LocalDate aujourdHui) {
        AutorisationDHeures autorisation = ligne.autorisation();
        AutorisationDHeures.Termes termes = autorisation.termes();
        AutorisationDHeures.Decision decision = autorisation.decision();
        return new VueAutorisation(autorisation.identifiant().toString(), termes.heures().heures(),
                termes.heures().periodicite(), services.choix(termes.visee().service()),
                termes.visee().besoins().orElse(null), termes.validite().du(), termes.validite().au().orElse(null),
                decision.renduLe(), decision.reference().orElse(null), ligne.etatLe(aujourdHui),
                autorisation.remplace().map(UUID::toString).orElse(null),
                ligne.remplaceePar().map(UUID::toString).orElse(null), decision.par(), decision.le());
    }

    private IdentifiantValeur service(ContexteAutorisation contexte, UUID service) {
        if (service == null) {
            return null;
        }
        return referentiels.exigerActive(contexte.etablissement(), ReferentielsDeLOrganisation.SERVICE_OFFERT, service)
                .id();
    }

    private void exigerLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (usagers.parIdentifiant(contexte, usager).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                    "Aucune fiche pour cet usager.");
        }
    }
}
