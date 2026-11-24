package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Devis 16.19 (ADR-0036) — le calendrier de conservation de l'établissement : par catégorie, la règle
 * en vigueur et l'historique de ses versions; la consignation d'une version nouvelle.
 *
 * <p>La plateforme applique un calendrier approuvé, elle ne l'écrit pas : chaque version cite la
 * référence de son approbation, et aucune durée n'est semée — une catégorie sans règle est « à fixer
 * par l'établissement », et ne détruit rien.
 */
public class GererLeCalendrierDeConservation {

    static final String CONSULTER = "conservation.calendrier.consulter";
    static final String ADMINISTRER = "conservation.calendrier.administrer";

    private final PortesDeLaConservation portes;

    public GererLeCalendrierDeConservation(PortesDeLaConservation portes) {
        this.portes = portes;
    }

    /**
     * Une version à consigner; {@code dureeMois} vide et {@code permanente} faux : « à fixer ».
     *
     * @param aLEcheance détruire ou archiver (ADR-0092); vide : détruire, comme avant l'archivage
     */
    public record NouvelleRegle(UUID categorie, Integer dureeMois, boolean permanente, PointDeDepart pointDeDepart,
                                LocalDate enVigueurLe, String referenceDApprobation, ActionALEcheance aLEcheance) {

        /** Une version qui détruit à l'échéance. */
        public NouvelleRegle(UUID categorie, Integer dureeMois, boolean permanente, PointDeDepart pointDeDepart,
                             LocalDate enVigueurLe, String referenceDApprobation) {
            this(categorie, dureeMois, permanente, pointDeDepart, enVigueurLe, referenceDApprobation, null);
        }
    }

    /** @param aLEcheance {@code DETRUIRE} ou {@code ARCHIVER} (ADR-0092) */
    public record VueRegle(UUID identifiant, int version, Integer dureeMois, boolean permanente, String dureeEnClair,
                           String pointDeDepart, String pointDeDepartEnClair, LocalDate enVigueurLe,
                           String referenceDApprobation, String consigneePar, Instant consigneeA, String aLEcheance,
                           String aLEcheanceEnClair) {

        static VueRegle de(RegleDeConservation regle) {
            TermesDeLaRegle termes = regle.termes();
            return new VueRegle(regle.consignation().identifiant(), regle.version(), termes.duree().mois(),
                    termes.duree().permanente(), termes.duree().enClair(), termes.pointDeDepart().name(),
                    termes.pointDeDepart().libelle(), termes.enVigueurLe(), termes.referenceDApprobation(),
                    regle.consignation().par(), regle.consignation().a(), termes.aLEcheance().name(),
                    termes.aLEcheance().libelle());
        }
    }

    public record VueActionALEcheance(String code, String libelle) {
    }

    /**
     * @param objet               ce que la plateforme épure pour la catégorie, {@code null} si rien
     * @param pointsDeDepartAdmis les points de départ que le code sait dater pour cet objet
     * @param enVigueur           la règle en vigueur aujourd'hui, {@code null} : à fixer
     * @param categorieDePiece    code de la catégorie de pièce jointe visée (ADR-0091), {@code null} sinon
     */
    public record VueCategorie(UUID identifiant, String libelle, boolean active, String objet, String objetEnClair,
                               List<String> pointsDeDepartAdmis, VueRegle enVigueur, List<VueRegle> versions,
                               String categorieDePiece) {
    }

    public record VuePointDeDepart(String code, String libelle) {
    }

    /** @param actionsALEcheance détruire, archiver (ADR-0092) */
    public record VueCalendrier(List<VueCategorie> categories, List<VuePointDeDepart> pointsDeDepart, String fuseau,
                                LocalDate aujourdhui, List<VueActionALEcheance> actionsALEcheance) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CONSERVATION)
    public VueCalendrier consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        Clock horloge = portes.horlogeDe(etablissement);
        LocalDate aujourdhui = LocalDate.now(horloge);
        CalendrierDeConservation calendrier = new CalendrierDeConservation(portes.calendrier().de(etablissement));
        List<VueCategorie> categories = portes.categories().de(etablissement).stream()
                .map(categorie -> vue(categorie, calendrier, aujourdhui))
                .filter(vue -> vue.active() || !vue.versions().isEmpty()).toList();
        return new VueCalendrier(categories, Arrays.stream(PointDeDepart.values())
                .map(point -> new VuePointDeDepart(point.name(), point.libelle())).toList(),
                horloge.getZone().getId(), aujourdhui, Arrays.stream(ActionALEcheance.values())
                .map(action -> new VueActionALEcheance(action.name(), action.libelle())).toList());
    }

    @Journalise(ActeJournalise.ADMINISTRER_LA_CONSERVATION)
    public UUID consigner(ContexteAutorisation contexte, NouvelleRegle nouvelle) {
        contexte.exigerPermission(ADMINISTRER, Role.ROLE_TS_ADMINISTRATION);
        if (nouvelle == null || nouvelle.categorie() == null) {
            throw new RegleMetierViolee("Choisissez la catégorie dont la règle change.");
        }
        IdentifiantEtablissement etablissement = contexte.etablissement();
        CategorieDeConservation categorie = portes.categorie(etablissement, nouvelle.categorie());
        CalendrierDeConservation calendrier = new CalendrierDeConservation(portes.calendrier().de(etablissement));
        RegleDeConservation regle = calendrier.consigner(categorie,
                new TermesDeLaRegle(new DureeDeConservation(nouvelle.dureeMois(), nouvelle.permanente()),
                        nouvelle.pointDeDepart(), nouvelle.enVigueurLe(), nouvelle.referenceDApprobation(),
                        Optional.ofNullable(nouvelle.aLEcheance()).orElse(ActionALEcheance.DETRUIRE)),
                new Consignation(portes.horodatage().nouvelIdentifiant(), etablissement,
                        contexte.identifiantUtilisateur(), portes.horodatage().maintenant()));
        portes.calendrier().ajouter(regle);
        return regle.consignation().identifiant();
    }

    private static VueCategorie vue(CategorieDeConservation categorie, CalendrierDeConservation calendrier,
                                    LocalDate aujourdhui) {
        List<String> admis = categorie.objet().map(ObjetConserve::pointsDeDepartAdmis)
                .map(points -> points.stream().map(Enum::name).toList())
                .orElseGet(() -> Arrays.stream(PointDeDepart.values()).map(Enum::name).toList());
        return new VueCategorie(categorie.id().valeur(), categorie.libelle(), categorie.estActive(),
                categorie.objet().map(Enum::name).orElse(null),
                categorie.objet().map(ObjetConserve::libelle).orElse("Aucune épuration par la plateforme"), admis,
                calendrier.enVigueur(categorie.id(), aujourdhui).map(VueRegle::de).orElse(null),
                calendrier.versions(categorie.id()).stream().map(VueRegle::de).toList(),
                categorie.categorieDePiece().orElse(null));
    }
}
