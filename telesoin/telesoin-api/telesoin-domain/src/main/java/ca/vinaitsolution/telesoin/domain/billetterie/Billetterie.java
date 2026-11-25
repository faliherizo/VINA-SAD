package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port d'écriture de la billetterie du soutien (Devis 14.1, 14.2; ADR-0105) : numéroter, ouvrir, ajouter un fait, et
 * relire une demande pour y faire un geste.
 *
 * <p>Contrat, commun à toute réalisation — tenue par Télésoin ou par l'outil de billetterie (ITSM) de l'organisme :
 * <ul>
 *   <li>les numéros d'une même année se suivent à partir de 1 et ne se répètent jamais, même sous des appels
 *       simultanés;</li>
 *   <li>une demande ouverte se relit avec son historique complet, dans l'ordre des faits; un fait ajouté s'y retrouve
 *       en dernier; rien ne se modifie ni ne s'efface;</li>
 *   <li>un fait déjà consigné (même identifiant) n'est pas ajouté deux fois;</li>
 *   <li>une demande inconnue se relit vide.</li>
 * </ul>
 */
public interface Billetterie {

    /** Le prochain numéro de référence de l'année, réservé pour une ouverture. */
    NumeroDeReference reserverUnNumero(int annee);

    /** Consigne une demande qui vient de s'ouvrir, avec les faits de son ouverture. */
    void ouvrir(BilletDeSoutien billet);

    /** Ajoute à l'historique le dernier fait de la demande, que vient d'y ajouter un geste. */
    void consigner(BilletDeSoutien billet);

    Optional<BilletDeSoutien> billet(UUID identifiant);

    /** Les demandes que la supervision a ouvertes pour cette alerte, de la plus récente à la plus ancienne. */
    List<BilletDeSoutien> ouvertesPourLAlerte(EmpreinteDAlerte empreinte);
}
