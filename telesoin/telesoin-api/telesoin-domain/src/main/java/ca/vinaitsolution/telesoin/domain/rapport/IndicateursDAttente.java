package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Appartenance;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Les deux indicateurs des cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175), calculés des faits
 * des demandes ({@link DemandeEnAttente}) et comparés aux cibles de l'établissement ({@link CiblesDeLEtablissement}).
 *
 * <p>Un même calcul pour le rapport, son export et son détail : la liste nominative derrière une ligne compte
 * exactement les demandes que la ligne compte.
 */
public final class IndicateursDAttente {

    /** Les deux mesures de la durée : l'attente en cours à la date, et l'attente écoulée jusqu'au premier service. */
    public enum MesureDeLAttente {
        EN_COURS,
        ECOULEE
    }

    private static final Comparator<Appartenance> ORDRE = Comparator
            .comparing((Appartenance appartenance) -> appartenance.niveau())
            .thenComparing(appartenance -> appartenance.regroupement().libelle());

    private final CiblesDeLEtablissement cibles;
    private final LocalDate jour;

    /**
     * @param jour le jour, au calendrier de l'établissement, où se lisent les cibles en vigueur : celui de la date
     *             de l'indicateur
     */
    public IndicateursDAttente(CiblesDeLEtablissement cibles, LocalDate jour) {
        this.cibles = cibles;
        this.jour = jour;
    }

    /**
     * Les usagers en attente d'un premier service à cette date, par regroupement (colonnes de
     * {@link TypeRapport#USAGERS_EN_ATTENTE_PREMIER_SERVICE}). Un usager compte une fois par regroupement, quel que
     * soit le nombre de ses demandes; la ligne de l'établissement paraît dès qu'une demande est lue, même à zéro.
     */
    public List<List<String>> usagersEnAttente(List<DemandeEnAttente> faits, Instant date) {
        Map<Appartenance, List<DemandeEnAttente>> parRegroupement = regrouper(faits);
        List<List<String>> lignes = new ArrayList<>();
        parRegroupement.forEach((appartenance, lues) -> {
            List<DemandeEnAttente> demandes = lues.stream().filter(fait -> fait.enAttenteA(date)).toList();
            if (demandes.isEmpty() && appartenance.niveau() != NiveauDeRegroupement.ETABLISSEMENT) {
                return;
            }
            Set<Object> usagers = new HashSet<>(demandes.stream().map(DemandeEnAttente::usager).toList());
            long inscrites = demandes.stream().filter(DemandeEnAttente::inscriteEnListe).count();
            EcartALaCible ecart = EcartALaCible.de(cibles.enVigueur(IndicateurCible.USAGERS_EN_ATTENTE,
                    appartenance.portee(), jour), Optional.of(BigDecimal.valueOf(usagers.size())));
            List<String> ligne = new ArrayList<>(List.of(appartenance.niveau().name(),
                    appartenance.regroupement().libelle(), String.valueOf(usagers.size()),
                    String.valueOf(demandes.size()), String.valueOf(inscrites)));
            ligne.addAll(ecart.cellules());
            lignes.add(ligne);
        });
        return lignes;
    }

    /**
     * La durée de l'attente par regroupement (colonnes de {@link TypeRapport#DUREE_ATTENTE_PREMIER_SERVICE}) : en
     * cours à la fin de la période, pour les demandes qui attendent encore; écoulée jusqu'au premier service, pour les
     * demandes servies dans la période.
     */
    public List<List<String>> dureesDeLAttente(List<DemandeEnAttente> faits, Instant debut, Instant fin) {
        Map<Appartenance, List<DemandeEnAttente>> parRegroupement = regrouper(faits);
        List<List<String>> lignes = new ArrayList<>();
        parRegroupement.forEach((appartenance, demandes) -> {
            List<Duration> enCours = demandes.stream().filter(fait -> fait.enAttenteA(fin))
                    .map(fait -> fait.attenteA(fin)).toList();
            List<Duration> ecoulees = demandes.stream().filter(fait -> fait.servieEntre(debut, fin))
                    .map(fait -> fait.attenteJusquAuPremierService().orElseThrow()).toList();
            boolean toujours = appartenance.niveau() == NiveauDeRegroupement.ETABLISSEMENT;
            ajouter(lignes, appartenance, MesureDeLAttente.EN_COURS, StatistiquesDAttente.de(enCours), toujours);
            ajouter(lignes, appartenance, MesureDeLAttente.ECOULEE, StatistiquesDAttente.de(ecoulees), toujours);
        });
        return lignes;
    }

    /**
     * Les demandes en attente à cette date qu'une ligne de l'indicateur des usagers en attente compte, bornées à la
     * portée d'équipe de qui les lit, la plus ancienne d'abord (critère 11.2). Au plus
     * {@link DetailOffert#LIGNES_AU_PLUS} + 1 : l'appelant sait qu'il y en a trop.
     *
     * @param ligne les valeurs des colonnes « niveau » et « regroupement » de la ligne forée
     */
    public static List<LigneDeDetail> detail(List<DemandeEnAttente> faits, Instant date, Map<String, String> ligne,
                                             PorteeDeLecture portee) {
        NiveauDeRegroupement niveau = niveau(ligne);
        String regroupement = ligne.getOrDefault("regroupement", "");
        return faits.stream()
                .filter(fait -> fait.enAttenteA(date) && fait.appartientA(niveau, regroupement)
                        && portee.couvre(Optional.of(fait.equipe())))
                .sorted(Comparator.comparing(DemandeEnAttente::recueA).thenComparing(DemandeEnAttente::demande))
                .limit(DetailOffert.LIGNES_AU_PLUS + 1L)
                .map(fait -> new LigneDeDetail(fait.demande().toString(), fait.usager(), fait.equipe(), List.of(
                        fait.recueA().toString(), fait.service().libelle(), fait.priorite().libelle(),
                        StatistiquesDAttente.enJours(fait.attenteA(date)).toPlainString(),
                        String.valueOf(fait.inscriteEnListe()))))
                .toList();
    }

    /**
     * Les demandes qu'une ligne de la durée de l'attente mesure (US-618, critère 11.2), bornées à la portée d'équipe
     * de qui les lit, la plus ancienne d'abord : en cours à la fin de la période, ou servies dans la période — les
     * mêmes que {@link #dureesDeLAttente}, pour que la liste redonne le nombre de la ligne.
     *
     * @param ligne les valeurs des colonnes « niveau », « regroupement » et « attente » de la ligne forée
     */
    public static List<LigneDeDetail> detailDeLaDuree(List<DemandeEnAttente> faits, Instant debut, Instant fin,
                                                      Map<String, String> ligne, PorteeDeLecture portee) {
        NiveauDeRegroupement niveau = niveau(ligne);
        String regroupement = ligne.getOrDefault("regroupement", "");
        MesureDeLAttente mesure = Arrays.stream(MesureDeLAttente.values())
                .filter(candidate -> candidate.name().equals(ligne.get("attente"))).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.rapport.mesure-de-l-attente-inconnue",
                        "Mesure de l'attente inconnue : attendu EN_COURS ou ECOULEE."));
        return faits.stream()
                .filter(fait -> mesure == MesureDeLAttente.EN_COURS ? fait.enAttenteA(fin) : fait.servieEntre(debut, fin))
                .filter(fait -> fait.appartientA(niveau, regroupement) && portee.couvre(Optional.of(fait.equipe())))
                .sorted(Comparator.comparing(DemandeEnAttente::recueA).thenComparing(DemandeEnAttente::demande))
                .limit(DetailOffert.LIGNES_AU_PLUS + 1L)
                .map(fait -> new LigneDeDetail(fait.demande().toString(), fait.usager(), fait.equipe(), List.of(
                        fait.recueA().toString(), fait.service().libelle(), fait.priorite().libelle(),
                        mesure == MesureDeLAttente.EN_COURS ? "" : fait.premierServiceA().toString(),
                        StatistiquesDAttente.enJours(mesure == MesureDeLAttente.EN_COURS ? fait.attenteA(fin)
                                : fait.attenteJusquAuPremierService().orElseThrow()).toPlainString())))
                .toList();
    }

    private static NiveauDeRegroupement niveau(Map<String, String> ligne) {
        return Arrays.stream(NiveauDeRegroupement.values())
                .filter(candidat -> candidat.name().equals(ligne.get("niveau"))).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.rapport.niveau-de-regroupement-inconnu",
                        "Niveau de regroupement inconnu : attendu ETABLISSEMENT, PROGRAMME, SERVICE ou PRIORITE."));
    }

    private void ajouter(List<List<String>> lignes, Appartenance appartenance, MesureDeLAttente mesure,
                         StatistiquesDAttente statistiques, boolean toujours) {
        if (statistiques.nombre() == 0 && !toujours) {
            return;
        }
        Optional<CibleDIndicateur> version = cibles.enVigueur(IndicateurCible.DUREE_DE_L_ATTENTE,
                appartenance.portee(), jour);
        Optional<BigDecimal> valeur = statistiques.nombre() == 0 ? Optional.empty()
                : Optional.of(statistiques.valeur(version.map(CibleDIndicateur::statistique)
                .orElse(StatistiqueCiblee.MEDIANE)));
        List<String> ligne = new ArrayList<>(List.of(appartenance.niveau().name(),
                appartenance.regroupement().libelle(), mesure.name(), String.valueOf(statistiques.nombre()),
                statistiques.moyenneJours().toPlainString(), statistiques.medianeJours().toPlainString(),
                statistiques.percentile90Jours().toPlainString()));
        statistiques.parTranche().forEach(nombre -> ligne.add(String.valueOf(nombre)));
        ligne.addAll(EcartALaCible.de(version, valeur).cellules());
        lignes.add(ligne);
    }

    /**
     * Les demandes de chaque regroupement, l'établissement d'abord, puis par niveau et libellé. Sans aucune demande, aucun
     * regroupement : un rapport vide dit l'absence de données plutôt que d'afficher des zéros; dès qu'il y a des
     * demandes, la ligne de l'établissement paraît, même à zéro, pour que sa cible se compare.
     */
    private static Map<Appartenance, List<DemandeEnAttente>> regrouper(List<DemandeEnAttente> faits) {
        Map<Appartenance, List<DemandeEnAttente>> parRegroupement = new LinkedHashMap<>();
        if (faits.isEmpty()) {
            return parRegroupement;
        }
        parRegroupement.put(new Appartenance(NiveauDeRegroupement.ETABLISSEMENT,
                DemandeEnAttente.Regroupement.ETABLISSEMENT), new ArrayList<>());
        faits.stream().flatMap(fait -> fait.appartenances().stream().map(appartenance -> Map.entry(appartenance, fait)))
                .sorted(Map.Entry.comparingByKey(ORDRE))
                .forEach(entree -> parRegroupement.computeIfAbsent(entree.getKey(), cle -> new ArrayList<>())
                        .add(entree.getValue()));
        return parRegroupement;
    }
}
