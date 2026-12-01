package ca.vinaitsolution.telesoin.application.parc;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Cycle logistique du parc d'appareils (sections 9, 11 et 12 de l'avis).
 *
 * <p>La plateforme <strong>pilote la logistique, elle n'effectue pas les déplacements</strong> —
 * position tenue au document 3 de la réponse, où la livraison et la récupération relèvent d'un
 * partenaire ou des ressources de proximité de l'établissement. Ce qu'elle apporte est la
 * traçabilité : quel appareil est chez qui, depuis quand, dans quel état, et ce qui doit être
 * récupéré.
 */
public class GererLeParc {

    private final DepotParc depotParc;
    private final DepotEpisodesSuivi depotEpisodes;
    private final Clock horloge;

    public GererLeParc(DepotParc depotParc, DepotEpisodesSuivi depotEpisodes, Clock horloge) {
        this.depotParc = depotParc;
        this.depotEpisodes = depotEpisodes;
        this.horloge = horloge;
    }

    public record CommandeEntree(String numeroDeSerie, FamilleAppareil famille, String modele) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void entrerEnParc(ContexteAutorisation contexte, CommandeEntree commande) {
        contexte.exigerPermission("objets-connectes.parc.gerer", Role.ROLE_TS_PARC);

        depotParc.parNumeroDeSerie(contexte, commande.numeroDeSerie()).ifPresent(existant -> {
            throw new RegleMetierViolee("refus.application.parc.appareil-porte-deja-numero-serie",
                    "Un appareil porte déjà le numéro de série « {{commande}} ».",
                    ParametreDeRefus.texte("commande", String.valueOf(commande.numeroDeSerie())));
        });

        depotParc.enregistrer(Appareil.entrerEnParc(commande.numeroDeSerie(),
                contexte.etablissement(), commande.famille(), commande.modele(), horloge.instant()));
    }

    /**
     * Attribue un appareil à un usager suivi.
     *
     * <p>Vérifie que l'usager a bien un suivi ouvert : attribuer un appareil à quelqu'un qui n'est
     * pas suivi produit un appareil sorti du stock, jamais réclamé, et invisible dans les compteurs
     * de réserve.
     */
    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void attribuer(ContexteAutorisation contexte, String numeroDeSerie,
                          IdentifiantUsager usager) {
        contexte.exigerPermission("objets-connectes.parc.attribuer",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION);

        depotEpisodes.episodeOuvertDe(contexte, usager).orElseThrow(() -> new RegleMetierViolee("refus.application.parc.usager-aucun-suivi-ouvert-appareil-resterait-sorti",
                "Cet usager n'a aucun suivi ouvert : l'appareil resterait sorti du stock sans "
                        + "jamais être réclamé."));

        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.attribuer(usager, horloge.instant());
        depotParc.enregistrer(appareil);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void activer(ContexteAutorisation contexte, String numeroDeSerie) {
        contexte.exigerPermission("objets-connectes.parc.gerer", Role.ROLE_TS_PARC);
        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.activer(horloge.instant());
        depotParc.enregistrer(appareil);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void signalerUnDefaut(ContexteAutorisation contexte, String numeroDeSerie, String motif) {
        contexte.exigerPermission("objets-connectes.parc.suivre",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT);
        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.signalerUnDefaut(motif, horloge.instant());
        depotParc.enregistrer(appareil);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void demanderLaRecuperation(ContexteAutorisation contexte, String numeroDeSerie,
                                       String motif) {
        contexte.exigerPermission("objets-connectes.parc.suivre",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT);
        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.demanderLaRecuperation(motif, horloge.instant());
        depotParc.enregistrer(appareil);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void mettreEnDesinfection(ContexteAutorisation contexte, String numeroDeSerie) {
        contexte.exigerPermission("objets-connectes.parc.gerer", Role.ROLE_TS_PARC);
        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.mettreEnDesinfection(horloge.instant());
        depotParc.enregistrer(appareil);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LE_PARC)
    public void remettreEnStock(ContexteAutorisation contexte, String numeroDeSerie) {
        contexte.exigerPermission("objets-connectes.parc.gerer", Role.ROLE_TS_PARC);
        Appareil appareil = charger(contexte, numeroDeSerie);
        appareil.remettreEnStock(horloge.instant());
        depotParc.enregistrer(appareil);
    }

    public record LigneParc(String numeroDeSerie, String famille, String libelleFamille, String modele,
                            String etat, String libelleEtat, String usager, Instant attribueA,
                            int reattributions, String motif) {
    }

    public Page<LigneParc> inventaire(ContexteAutorisation contexte, EtatAppareil etat,
                                      FamilleAppareil famille, Pagination pagination) {
        contexte.exigerPermission("objets-connectes.parc.consulter",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        return depotParc.inventaire(contexte, etat, famille, pagination)
                .transformer(GererLeParc::versLigne);
    }

    public List<LigneParc> chezLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("objets-connectes.parc.suivre",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT);
        return depotParc.chezLUsager(contexte, usager).stream().map(GererLeParc::versLigne).toList();
    }

    public DepotParc.CompteursParc compteurs(ContexteAutorisation contexte) {
        contexte.exigerPermission("objets-connectes.parc.compter",
                Role.ROLE_TS_PARC, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_EXTRACTION);
        return depotParc.compteurs(contexte);
    }

    private Appareil charger(ContexteAutorisation contexte, String numeroDeSerie) {
        Appareil appareil = depotParc.parNumeroDeSerie(contexte, numeroDeSerie)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.parc.appareil-introuvable",
                        "Appareil introuvable : {{numeroDeSerie}}",
                        ParametreDeRefus.texte("numeroDeSerie", String.valueOf(numeroDeSerie))));
        contexte.exigerMemeEtablissement(appareil.etablissement());
        return appareil;
    }

    private static LigneParc versLigne(Appareil appareil) {
        return new LigneParc(
                appareil.numeroDeSerie(),
                appareil.famille().name(),
                appareil.famille().libelle(),
                appareil.modele(),
                appareil.etat().name(),
                appareil.etat().libelle(),
                appareil.usagerCourant().map(Object::toString).orElse(null),
                appareil.attribueA().orElse(null),
                appareil.reattributions(),
                appareil.motifDuDernierChangement().orElse(null));
    }
}
