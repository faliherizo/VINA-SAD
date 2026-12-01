package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.CiblesDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.NiveauDeRegroupement;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175) : les lire, avec leur historique, et en
 * déclarer une nouvelle version — l'établissement les fixe, la solution n'en livre aucune.
 *
 * <p>Lire les cibles demande le droit de consulter les rapports, puisqu'elles s'y affichent; en déclarer demande
 * {@code rapports.cibles.gerer}, du pilotage. Une version s'ajoute, rien ne se réécrit. Les cibles ne nomment aucun
 * usager : leur lecture n'est pas journalisée, leur déclaration l'est.
 */
public class GererLesCiblesDIndicateurs {

    static final String CONSULTER = "rapports.rapports.consulter";
    static final String GERER = "rapports.cibles.gerer";

    private final DepotCiblesDIndicateurs depot;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    public GererLesCiblesDIndicateurs(DepotCiblesDIndicateurs depot, ConsulterLesReferentiels referentiels,
                                      CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /**
     * Une version de cible à déclarer.
     *
     * @param valeur la valeur du regroupement visé; absente pour l'établissement entier
     * @param cible  la cible dans l'unité de l'indicateur; absente, la cible reste à fixer
     * @param au     dernier jour de validité, facultatif
     */
    public record CommandeCible(String indicateur, String statistique, String niveau, UUID valeur, BigDecimal cible,
                                LocalDate du, LocalDate au, String source) {
    }

    /** Un indicateur ciblable : son unité, les statistiques qu'il admet et le rapport qui le lit. */
    public record VueIndicateur(String code, String unite, List<String> statistiques, String rapport) {
    }

    /**
     * Une version de cible.
     *
     * @param regroupement la valeur visée en clair; absente pour l'établissement
     * @param etat         EN_VIGUEUR, A_VENIR, REMPLACEE ou ECHUE aujourd'hui
     */
    public record VueVersion(String identifiant, String indicateur, String unite, String statistique, String niveau,
                             VueChoix regroupement, BigDecimal valeur, LocalDate du, LocalDate au, String source,
                             String etat, String declareePar, Instant declareeLe) {
    }

    /**
     * Les cibles de l'établissement.
     *
     * @param regroupements par niveau, les valeurs qu'une cible peut viser — vide pour qui ne peut pas déclarer
     * @param versions      la plus récemment déclarée d'abord
     */
    public record VueCibles(LocalDate aujourdHui, List<VueIndicateur> indicateurs,
                            Map<String, List<VueChoix>> regroupements, List<VueVersion> versions,
                            boolean peutDeclarer) {
    }

    public VueCibles consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        return vue(contexte);
    }

    @Journalise(ActeJournalise.DECLARER_UNE_CIBLE_D_INDICATEUR)
    public VueCibles declarer(ContexteAutorisation contexte, CommandeCible commande) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_PILOTAGE);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.rapport.declarez-la-cible",
                    "Déclarez la cible : son indicateur, sa statistique, sa portée et le jour où elle commence.");
        }
        IndicateurCible indicateur = parmi(IndicateurCible.values(), commande.indicateur(), "indicateur");
        StatistiqueCiblee statistique = parmi(StatistiqueCiblee.values(), commande.statistique(), "statistique");
        NiveauDeRegroupement niveau = parmi(NiveauDeRegroupement.values(), commande.niveau(), "niveau");
        // La portée seule dit si une valeur est attendue : une valeur nommée se vérifie au référentiel du niveau.
        IdentifiantValeur valeur = commande.valeur() == null ? null : niveau.referentiel()
                .map(type -> referentiels.exigerActive(contexte.etablissement(), type, commande.valeur()).id())
                .orElseGet(() -> new IdentifiantValeur(commande.valeur()));
        PorteeDeCible portee = new PorteeDeCible(niveau, valeur);
        depot.declarer(new CibleDIndicateur(identifiants.get(), contexte.etablissement(), indicateur, statistique,
                portee, commande.cible(), new CibleDIndicateur.Validite(commande.du(), commande.au()),
                commande.source(), new CibleDIndicateur.Declaration(contexte.identifiantUtilisateur(),
                calendrier.horlogeDe(contexte.etablissement()).instant())));
        return vue(contexte);
    }

    private VueCibles vue(ContexteAutorisation contexte) {
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        CiblesDeLEtablissement cibles = CiblesDeLEtablissement.de(depot.versions(contexte));
        Map<NiveauDeRegroupement, List<ValeurDeReferentiel>> valeurs = new LinkedHashMap<>();
        for (NiveauDeRegroupement niveau : NiveauDeRegroupement.values()) {
            niveau.referentiel().ifPresent(type -> valeurs.put(niveau,
                    referentiels.referentiel(contexte.etablissement(), type).valeurs()));
        }
        boolean peutDeclarer = contexte.possedePermission(GERER, Role.ROLE_TS_PILOTAGE);
        Map<String, List<VueChoix>> regroupements = new LinkedHashMap<>();
        if (peutDeclarer) {
            valeurs.forEach((niveau, liste) -> regroupements.put(niveau.name(),
                    liste.stream().filter(ValeurDeReferentiel::active).map(VueChoix::de).toList()));
        }
        List<VueVersion> versions = cibles.versions().stream()
                .map(version -> vue(version, cibles.etat(version, aujourdHui), valeurs)).toList();
        List<VueIndicateur> indicateurs = Arrays.stream(IndicateurCible.values())
                .map(indicateur -> new VueIndicateur(indicateur.name(), indicateur.unite().name(),
                        indicateur.statistiques().stream().map(StatistiqueCiblee::name).toList(),
                        indicateur.rapport().code())).toList();
        return new VueCibles(aujourdHui, indicateurs, regroupements, versions, peutDeclarer);
    }

    private static VueVersion vue(CibleDIndicateur version, CiblesDeLEtablissement.Etat etat,
                                  Map<NiveauDeRegroupement, List<ValeurDeReferentiel>> valeurs) {
        VueChoix regroupement = version.portee().valeurEventuelle()
                .map(valeur -> enClair(valeurs.getOrDefault(version.portee().niveau(), List.of()), valeur))
                .orElse(null);
        return new VueVersion(version.identifiant().toString(), version.indicateur().name(),
                version.indicateur().unite().name(), version.statistique().name(), version.portee().niveau().name(),
                regroupement, version.valeur(), version.validite().du(), version.validite().au(), version.source(),
                etat.name(), version.declaration().par(), version.declaration().le());
    }

    /**
     * Une valeur que le référentiel ne connaît plus garde son identifiant, sans libellé : l'écran la dit retirée plutôt
     * que de montrer un identifiant, et l'historique ne se perd pas.
     */
    private static VueChoix enClair(List<ValeurDeReferentiel> valeurs, IdentifiantValeur valeur) {
        return valeurs.stream().filter(candidate -> candidate.id().equals(valeur)).findFirst().map(VueChoix::de)
                .orElseGet(() -> new VueChoix(valeur.valeur().toString(), "", "", false));
    }

    private static <E extends Enum<E>> E parmi(E[] valeurs, String saisi, String champ) {
        return Arrays.stream(valeurs).filter(valeur -> valeur.name().equals(saisi)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.rapport.valeur-de-cible-inconnue",
                        "Valeur inconnue pour « {{champ}} » : « {{saisi}} ».", ParametreDeRefus.texte("champ", champ),
                        ParametreDeRefus.texte("saisi", String.valueOf(saisi))));
    }
}
