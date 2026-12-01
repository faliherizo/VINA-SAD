package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;

/**
 * Suivre en direct le dossier d'un usager : s'abonner à son fil, à ses appels et à ses notifications.
 *
 * <p>Un abonnement temps réel est une <strong>lecture</strong> du dossier, étalée dans le temps :
 * chaque message, chaque appel qui y sera diffusé parviendra à l'abonné. Il se décide donc
 * exactement comme la lecture du fil par HTTP — même titre d'accès, même portée d'équipe —, et
 * jamais par une règle propre au transport, qui finirait par diverger de l'originale.
 *
 * <p>Une condition s'y ajoute, que la lecture HTTP n'a pas besoin d'écrire : le dossier doit
 * appartenir à l'établissement de la session. Par HTTP, le cloisonnement des lectures en base suffit
 * — le fil d'un usager d'un autre établissement revient vide. Un sujet de diffusion, lui, ne lit
 * rien en base : il se nomme par l'identifiant de l'usager, et le titre professionnel ne connaît pas
 * l'établissement de l'usager visé. Sans cette vérification, une intervenante d'un établissement
 * recevrait en direct les messages d'un usager d'un autre.
 */
public class SuivreUnDossierEnDirect {

    private final DepotUsagers usagers;
    private final DepotEpisodesSuivi episodes;
    private final PorteeDAccesAuDossier portee;

    public SuivreUnDossierEnDirect(DepotUsagers usagers, DepotEpisodesSuivi episodes,
                                   PorteeDAccesAuDossier portee) {
        this.usagers = usagers;
        this.episodes = episodes;
        this.portee = portee;
    }

    /**
     * Refuse l'abonnement à un dossier que la session ne pourrait pas lire.
     *
     * @throws AccesRefuse si le dossier n'est pas de l'établissement de la session, ou si la session
     *                     n'a aucun titre à le consulter
     */
    public void exigerLAbonnement(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (!estDeLEtablissement(contexte, usager)) {
            throw new AccesRefuse("refus.application.communication.dossier-appartient-votre-etablissement",
                    "Ce dossier n'appartient pas à votre établissement.");
        }
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }

    /**
     * Le registre et l'épisode ouvert sont lus tous deux, et l'un suffit : un épisode de suivi peut
     * précéder la fiche au registre, et c'est précisément pendant un suivi que l'on écrit et que l'on
     * appelle.
     */
    private boolean estDeLEtablissement(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return usagers.parIdentifiant(contexte, usager).isPresent()
                || episodes.episodeOuvertDe(contexte, usager).isPresent();
    }
}
