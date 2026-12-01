package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un accès sécurisé en lecture seule, accordé à un partenaire nommé au plan (addenda 1, Q18; critère 8.2;
 * ADR-0178). Rien n'est ouvert par défaut : l'accès est un geste de l'équipe, borné par une date de fin, et se
 * retire. Il ne donne qu'à lire — la version en vigueur du plan, et de ses éléments ceux que sa portée et les règles
 * du type du partenaire ouvrent — et rien d'autre du dossier.
 *
 * @param nomination la nomination du partenaire au plan sur laquelle l'accès repose
 * @param lecture    sa portée et sa date de fin
 * @param accord     qui l'a accordé, et quand
 */
public record AccesAuPlan(UUID identifiant, IdentifiantEtablissement etablissement, UUID nomination, PlanVise vise,
                          UUID partenaire, Lecture lecture, InscriptionAuPlan accord,
                          Optional<RetraitAuPlan> retrait) {

    /** Au plus un an : l'accès se renouvelle plutôt que de rester ouvert sans relecture (à valider, ADR-0178). */
    public static final int DUREE_MAXIMALE_EN_JOURS = 365;

    /** Ce que l'accès ouvre, et jusqu'à quand — date de fin comprise. */
    public record Lecture(PorteeDeLaLecture portee, LocalDate jusquAu) {

        public Lecture {
            if (portee == null || jusquAu == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.acces-au-plan-dit-portee-et-fin",
                        "Un accès au plan dit sa portée et sa date de fin.");
            }
        }
    }

    public AccesAuPlan {
        if (identifiant == null || etablissement == null || nomination == null || vise == null || partenaire == null
                || lecture == null || accord == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.acces-au-plan-nomme-nomination-auteur",
                    "Un accès au plan nomme sa nomination, son partenaire, sa portée, son auteur et sa date.");
        }
        retrait = Objects.requireNonNullElse(retrait, Optional.empty());
    }

    /**
     * Accorde un accès sur cette nomination active : la date de fin ne précède pas aujourd'hui et ne dépasse pas
     * {@link #DUREE_MAXIMALE_EN_JOURS} jours.
     */
    public static AccesAuPlan accorder(UUID identifiant, PartenaireAuPlan nomination, Lecture lecture,
                                       InscriptionAuPlan accord, LocalDate aujourdhui) {
        if (!nomination.estActive()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.acces-sur-nomination-retiree",
                    "Ce partenaire est retiré du plan : nommez-le de nouveau avant de lui ouvrir le plan.");
        }
        LocalDate limite = aujourdhui.plusDays(DUREE_MAXIMALE_EN_JOURS);
        if (lecture.jusquAu().isBefore(aujourdhui) || lecture.jusquAu().isAfter(limite)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.fin-d-acces-au-plan-entre-bornes",
                    "La fin de l'accès va d'aujourd'hui au {{limite}} : un accès se renouvelle au plus tard après "
                    + "{{jours}} jours.", ParametreDeRefus.jour("limite", limite),
                    ParametreDeRefus.nombre("jours", DUREE_MAXIMALE_EN_JOURS));
        }
        return new AccesAuPlan(identifiant, nomination.etablissement(), nomination.identifiant(), nomination.vise(),
                nomination.partenaire(), lecture, accord, Optional.empty());
    }

    public boolean estActif() {
        return retrait.isEmpty();
    }

    /** L'état de l'accès à cette date. */
    public EtatDeLAccesAuPlan etatAu(LocalDate jour) {
        if (!estActif()) {
            return EtatDeLAccesAuPlan.RETIRE;
        }
        return jour.isAfter(lecture.jusquAu()) ? EtatDeLAccesAuPlan.ECHU : EtatDeLAccesAuPlan.EN_VIGUEUR;
    }

    /** Le même accès, retiré; une seule fois. */
    public AccesAuPlan retirer(RetraitAuPlan leRetrait) {
        Objects.requireNonNull(leRetrait, "retrait");
        if (!estActif()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.acces-au-plan-deja-retire",
                    "Cet accès au plan est déjà retiré.");
        }
        return new AccesAuPlan(identifiant, etablissement, nomination, vise, partenaire, lecture, accord,
                Optional.of(leRetrait));
    }

    /**
     * Vrai si ce compte peut lire le plan à cette date : accès en vigueur, sur cette nomination encore active et
     * ouverte au compte, du même partenaire, et usager qui admet le partage avec les partenaires (ADR-0028).
     */
    public boolean lisiblePar(PartenaireAuPlan saNomination, String compte, LocalDate jour,
                              boolean usagerAdmetLePartage) {
        return etatAu(jour) == EtatDeLAccesAuPlan.EN_VIGUEUR && saNomination.identifiant().equals(nomination)
                && saNomination.partenaire().equals(partenaire) && saNomination.estActive()
                && saNomination.ouverteA(compte) && usagerAdmetLePartage;
    }

    /** La portée qui s'applique : le plan complet seulement si l'accès le dit et que le type du partenaire le montre. */
    public PorteeDeLaLecture porteeEffective(boolean typeMontreLePlanComplet) {
        return lecture.portee() == PorteeDeLaLecture.PLAN_COMPLET && typeMontreLePlanComplet
                ? PorteeDeLaLecture.PLAN_COMPLET : PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT;
    }

    /** Les éléments que le partenaire de ce nom lit, selon la portée effective. */
    public List<ElementDuContenu> elementsLisibles(List<ElementDuContenu> elements, String nomDuPartenaire,
                                                   boolean typeMontreLePlanComplet) {
        if (porteeEffective(typeMontreLePlanComplet) == PorteeDeLaLecture.PLAN_COMPLET) {
            return List.copyOf(elements);
        }
        return elements.stream().filter(element -> element.concerne(nomDuPartenaire)).toList();
    }
}
