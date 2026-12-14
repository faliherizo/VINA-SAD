package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.PieceJustificative;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Le titre d'une représentation, tel que la désignation et la revue le saisissent (US-646) : la qualité, active au
 * référentiel et qui représente encore cet usager; la pièce, si elle est saisie; l'échéance, proposée par
 * l'établissement si elle est laissée vide.
 */
final class TitresDeRepresentation {

    private final ConsulterLesReferentiels referentiels;
    private final SituationsDesUsagers situations;

    TitresDeRepresentation(ConsulterLesReferentiels referentiels, SituationsDesUsagers situations) {
        this.referentiels = referentiels;
        this.situations = situations;
    }

    /**
     * La qualité choisie, sa pièce et son échéance.
     *
     * @param qualite            valeur du référentiel {@value QualiteDeRepresentation#REFERENTIEL}
     * @param natureDeLaPiece    vide si aucune pièce n'est saisie
     * @param referenceDeLaPiece vide si aucune pièce n'est saisie
     * @param echeance           nulle pour l'échéance que l'établissement propose
     */
    record Saisie(UUID qualite, String natureDeLaPiece, String referenceDeLaPiece, LocalDate echeance) {
    }

    Representation.Titre titre(ContexteAutorisation contexte, Usager fiche, Saisie saisie, GesteDuPersonnel geste) {
        QualiteDeRepresentation qualite = QualiteDeRepresentation.de(referentiels.exigerActive(
                contexte.etablissement(), QualiteDeRepresentation.REFERENTIEL, saisie.qualite()));
        PolitiqueDeRepresentation politique = situations.politique(contexte.etablissement());
        AccesAuDossier.exigerQueLaQualiteRepresente(situations.de(contexte, fiche), qualite.lieeALaMinorite(),
                politique.accesDuParentApresLeSeuil());
        boolean sansPiece = estVide(saisie.natureDeLaPiece()) && estVide(saisie.referenceDeLaPiece());
        Optional<PieceJustificative> piece = sansPiece ? Optional.empty()
                : Optional.of(new PieceJustificative(saisie.natureDeLaPiece(), saisie.referenceDeLaPiece()));
        LocalDate echeance = saisie.echeance() == null ? politique.echeanceProposee(geste.jour()) : saisie.echeance();
        return new Representation.Titre(qualite, piece, echeance);
    }

    private static boolean estVide(String texte) {
        return texte == null || texte.isBlank();
    }
}
