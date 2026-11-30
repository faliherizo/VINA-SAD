package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.EtatPersisteAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.TransitionAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.suivi.EtatPersisteEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.TransitionSuivi;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Traduction entre les agrégats du domaine et les entités de persistance.
 *
 * <p>Cette traduction explicite est le prix de l'indépendance du domaine : aucune annotation JPA ne
 * remonte dans le cœur métier, aucun agrégat n'est contraint par les besoins de l'ORM.
 */
final class MappeursJpa {

    private MappeursJpa() {
    }

    // ---------------------------------------------------------------- Mesure

    static MesureJpa versJpa(Mesure mesure) {
        MesureJpa entite = new MesureJpa();
        entite.setId(mesure.identifiant());
        entite.setUsagerId(mesure.usager().valeur());
        entite.setEtablissement(mesure.etablissement().code());
        entite.setParametre(mesure.parametre());
        entite.setValeur(mesure.valeur());
        entite.setUnite(mesure.unite());
        entite.setPriseA(mesure.priseA());
        entite.setRecueA(mesure.recueA());
        entite.setNumeroSerieAppareil(mesure.numeroSerieAppareil());
        entite.setModeCollecte(mesure.modeCollecte());
        entite.setMesureCorrigee(mesure.mesureCorrigee());
        return entite;
    }

    static Mesure versDomaine(MesureJpa entite) {
        return new Mesure(
                entite.getId(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getParametre(),
                entite.getValeur(),
                entite.getUnite(),
                entite.getPriseA(),
                entite.getRecueA(),
                entite.getNumeroSerieAppareil(),
                entite.getModeCollecte(),
                entite.getMesureCorrigee());
    }

    // ------------------------------------------------------- Mesure attendue

    static MesureAttendueJpa versJpa(MesureAttendue attendue) {
        MesureAttendueJpa entite = new MesureAttendueJpa();
        entite.setId(attendue.identifiant());
        entite.setUsagerId(attendue.usager().valeur());
        entite.setEtablissement(attendue.etablissement().code());
        entite.setParametre(attendue.parametre());
        entite.setEcheance(attendue.echeance());
        entite.setToleranceSecondes(attendue.tolerance().getSeconds());
        entite.setVersionProtocole(attendue.numeroVersionProtocole());
        entite.setStatut(attendue.statut());
        entite.setResolueA(attendue.resolueA().orElse(null));
        entite.setMesureRattachee(attendue.mesureRattachee().orElse(null));
        entite.setBasculeRetroactiveA(attendue.basculeRetroactiveA().orElse(null));
        return entite;
    }

    static MesureAttendue versDomaine(MesureAttendueJpa entite) {
        PlanificationMesure planification = new PlanificationMesure(
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getParametre(),
                entite.getEcheance(),
                Duration.ofSeconds(entite.getToleranceSecondes()),
                entite.getVersionProtocole());
        EtatPersisteOccurrence etat = new EtatPersisteOccurrence(
                entite.getStatut(),
                entite.getResolueA(),
                entite.getMesureRattachee(),
                entite.getBasculeRetroactiveA());
        return MesureAttendue.reconstituer(entite.getId(), planification, etat);
    }

    // ---------------------------------------------------------------- Alerte

    /**
     * Recopie l'état courant de l'alerte sur son entité, neuve ou déjà en base. Les transitions n'en
     * font pas partie : c'est un historique en ajout seul, que le dépôt complète ligne par ligne
     * ({@link #versJpa(TransitionAlerte, AlerteJpa)}) sans jamais réécrire l'existant (FONC-T02).
     */
    static void copierEtat(Alerte alerte, AlerteJpa entite) {
        entite.setId(alerte.identifiant());
        entite.setUsagerId(alerte.usager().valeur());
        entite.setEtablissement(alerte.etablissement().code());
        entite.setCodeRegle(alerte.codeRegle());
        entite.setMotif(alerte.motif());
        entite.setNiveau(alerte.niveau());
        entite.setParametre(alerte.parametre());
        entite.setValeurDeclenchante(alerte.valeurDeclenchante());
        alerte.seuilApplique().ifPresent(seuil -> {
            entite.setSeuilBorneInferieure(seuil.borneInferieure());
            entite.setSeuilBorneSuperieure(seuil.borneSuperieure());
        });
        entite.setVersionSeuils(alerte.numeroVersionSeuils());
        entite.setMesureDeclenchante(alerte.mesureDeclenchante().orElse(null));
        entite.setGenereeA(alerte.genereeA());
        entite.setEtat(alerte.etat());
        entite.setEquipeId(alerte.equipeResponsable().map(IdentifiantEquipe::valeur).orElse(null));
        entite.setIntervenantResponsable(alerte.intervenantResponsable().orElse(null));
        entite.setDispositionValeurId(alerte.disposition().map(IdentifiantValeur::valeur).orElse(null));
        entite.setFauxPositif(alerte.estFauxPositif());
        entite.setConsulteeA(alerte.delaiAvantConsultation()
                .map(delai -> alerte.genereeA().plus(delai)).orElse(null));
        entite.setPriseEnChargeA(alerte.delaiAvantPriseEnCharge()
                .map(delai -> alerte.genereeA().plus(delai)).orElse(null));
        entite.setFermeeA(alerte.delaiAvantFermeture()
                .map(delai -> alerte.genereeA().plus(delai)).orElse(null));
    }

    static TransitionAlerteJpa versJpa(TransitionAlerte transition, AlerteJpa alerte) {
        TransitionAlerteJpa ligne = new TransitionAlerteJpa();
        ligne.setAlerte(alerte);
        ligne.setEtat(transition.etat());
        ligne.setSurvenueA(transition.survenueA());
        ligne.setAuteur(transition.auteur());
        ligne.setNote(transition.note());
        return ligne;
    }

    static Alerte versDomaine(AlerteJpa entite) {
        SignalementAlerte signalement = new SignalementAlerte(
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getCodeRegle(),
                entite.getMotif(),
                entite.getNiveau(),
                entite.getParametre(),
                entite.getValeurDeclenchante(),
                versSeuil(entite.getSeuilBorneInferieure(), entite.getSeuilBorneSuperieure()).orElse(null),
                entite.getVersionSeuils(),
                entite.getMesureDeclenchante(),
                Optional.ofNullable(entite.getEquipeId()).map(IdentifiantEquipe::new).orElse(null));

        List<TransitionAlerte> transitions = entite.getTransitions().stream()
                .map(ligne -> new TransitionAlerte(ligne.getEtat(), ligne.getSurvenueA(),
                        ligne.getAuteur(), ligne.getNote()))
                .toList();

        EtatPersisteAlerte etat = new EtatPersisteAlerte(
                entite.getEtat(),
                entite.getIntervenantResponsable(),
                Optional.ofNullable(entite.getDispositionValeurId()).map(IdentifiantValeur::new).orElse(null),
                entite.isFauxPositif(),
                entite.getConsulteeA(),
                entite.getPriseEnChargeA(),
                entite.getFermeeA(),
                transitions);

        return Alerte.reconstituer(entite.getId(), signalement, entite.getGenereeA(), etat);
    }

    // --------------------------------------------------------- Épisode suivi

    /** Recopie l'état courant de l'épisode; ses transitions suivent la même règle que celles d'une alerte. */
    static void copierEtat(EpisodeSuivi episode, EpisodeSuiviJpa entite) {
        entite.setId(episode.identifiant());
        entite.setUsagerId(episode.usager().valeur());
        entite.setEtablissement(episode.etablissement().code());
        entite.setCodeProtocole(episode.protocole().map(ProtocoleDuSuivi::code).orElse(null));
        entite.setVersionProtocole(episode.protocole().map(ProtocoleDuSuivi::version).orElse(null));
        entite.setEquipeId(episode.equipeResponsable().map(IdentifiantEquipe::valeur).orElse(null));
        entite.setEtat(episode.etat());
        entite.setActiveA(episode.activeA());
        entite.setClotureA(episode.clotureA().orElse(null));
    }

    static TransitionSuiviJpa versJpa(TransitionSuivi transition, EpisodeSuiviJpa episode) {
        TransitionSuiviJpa ligne = new TransitionSuiviJpa();
        ligne.setEpisode(episode);
        ligne.setEtat(transition.etat());
        ligne.setSurvenueA(transition.survenueA());
        ligne.setAuteur(transition.auteur());
        ligne.setNote(transition.note());
        return ligne;
    }

    static EpisodeSuivi versDomaine(EpisodeSuiviJpa entite) {
        OuvertureEpisode ouverture = new OuvertureEpisode(
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getCodeProtocole() == null ? null
                        : new ProtocoleDuSuivi(entite.getCodeProtocole(), entite.getVersionProtocole()),
                Optional.ofNullable(entite.getEquipeId()).map(IdentifiantEquipe::new).orElse(null));

        List<TransitionSuivi> transitions = entite.getTransitions().stream()
                .map(ligne -> new TransitionSuivi(ligne.getEtat(), ligne.getSurvenueA(),
                        ligne.getAuteur(), ligne.getNote()))
                .toList();

        return EpisodeSuivi.reconstituer(entite.getId(), ouverture,
                new EtatPersisteEpisode(entite.getEtat(), entite.getActiveA(), entite.getClotureA(),
                        transitions));
    }

    // ------------------------------------------------------------ Paramétrage

    static JeuDeSeuilsJpa versJpa(JeuDeSeuils seuils) {
        JeuDeSeuilsJpa entite = new JeuDeSeuilsJpa();
        entite.setUsagerId(seuils.usager().valeur());
        entite.setNumeroVersion(seuils.numeroVersion());
        entite.setEntreeEnVigueur(seuils.entreeEnVigueur());
        entite.setAuteur(seuils.auteur());
        entite.setMotif(seuils.motif());

        List<JeuDeSeuilsJpa.LigneSeuil> lignes = new ArrayList<>();
        seuils.seuils().forEach((parametre, seuil) -> {
            JeuDeSeuilsJpa.LigneSeuil ligne = new JeuDeSeuilsJpa.LigneSeuil();
            ligne.setParametre(parametre);
            ligne.setBorneInferieure(seuil.borneInferieure());
            ligne.setBorneSuperieure(seuil.borneSuperieure());
            lignes.add(ligne);
        });
        entite.setLignes(lignes);
        return entite;
    }

    static JeuDeSeuils versDomaine(JeuDeSeuilsJpa entite) {
        Map<Parametre, Seuil> seuils = new EnumMap<>(Parametre.class);
        entite.getLignes().forEach(ligne ->
                versSeuil(ligne.getBorneInferieure(), ligne.getBorneSuperieure())
                        .ifPresent(seuil -> seuils.put(ligne.getParametre(), seuil)));

        return new JeuDeSeuils(
                new IdentifiantUsager(entite.getUsagerId()),
                entite.getNumeroVersion(),
                entite.getEntreeEnVigueur(),
                entite.getAuteur(),
                entite.getMotif(),
                seuils);
    }

    static RegleAlerte versDomaine(RegleAlerteJpa entite) {
        return switch (entite.getTypeRegle()) {
            case HORS_SEUIL -> new RegleAlerte.HorsSeuil(
                    entite.getCode(), entite.getParametre(), entite.getNiveau());
            case VARIATION_SUR_FENETRE -> new RegleAlerte.VariationSurFenetre(
                    entite.getCode(), entite.getParametre(), entite.getNiveau(),
                    entite.getDeltaDeclencheur(), Duration.ofSeconds(entite.getFenetreSecondes()));
            case ABSENCE_DE_MESURE -> new RegleAlerte.AbsenceDeMesure(
                    entite.getCode(), entite.getParametre(), entite.getNiveau(),
                    entite.getOccurrencesConsecutives());
            case SUR_REPONSE -> new RegleAlerte.ReponseAuQuestionnaire(
                    entite.getCode(), entite.getParametre(), entite.getNiveau(),
                    entite.getCodeQuestionnaire(), entite.getCodeQuestion(),
                    codesDe(entite.getReponsesDeclenchantes()),
                    Duration.ofSeconds(entite.getFenetreSecondes()),
                    Boolean.TRUE.equals(entite.getExigeMesureHorsSeuil()));
        };
    }

    /** Codes de réponse stockés séparés par des virgules : ils n'en contiennent pas. */
    static java.util.Set<String> codesDe(String valeurs) {
        if (valeurs == null || valeurs.isBlank()) {
            return java.util.Set.of();
        }
        return new java.util.LinkedHashSet<>(java.util.Arrays.stream(valeurs.split(","))
                .map(String::trim).filter(valeur -> !valeur.isEmpty()).toList());
    }

    private static Optional<Seuil> versSeuil(java.math.BigDecimal inferieure,
                                             java.math.BigDecimal superieure) {
        if (inferieure == null && superieure == null) {
            return Optional.empty();
        }
        return Optional.of(new Seuil(inferieure, superieure));
    }

    static UUID identifiantOuNouveau(UUID identifiant) {
        return identifiant != null ? identifiant : UUID.randomUUID();
    }
}
