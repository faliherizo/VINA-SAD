package ca.vinaitsolution.telesoin.application.debit;

import ca.vinaitsolution.telesoin.domain.debit.Consommation;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import java.time.Clock;
import java.time.Instant;

/**
 * Compte une requête d'un client contre son quota (Devis 19.2, ADR-0049).
 *
 * <p>Le client est désigné par une clé lisible — « compte:… », « adresse:… » — que ce cas
 * d'utilisation condense avant de la confier au compteur. Un compteur partagé est une table que
 * l'exploitation consulte, sauvegarde et réplique : il n'a aucune raison d'y lire une adresse IP ou
 * un identifiant de connexion, et l'empreinte suffit à distinguer les clients.
 */
public class ConsommerUnQuota {

    private final CompteurParFenetre compteur;
    private final FonctionDEmpreinte empreintes;
    private final Clock horloge;

    public ConsommerUnQuota(CompteurParFenetre compteur, FonctionDEmpreinte empreintes, Clock horloge) {
        this.compteur = compteur;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    public Consommation consommer(String client, Quota quota) {
        Instant maintenant = horloge.instant();
        FenetreDeQuota fenetre = quota.fenetreAu(maintenant);
        String cle = empreintes.calculer(quota.limite() + "/" + quota.duree() + "|" + client).valeur();
        return quota.constater(compteur.incrementer(cle, fenetre), fenetre, maintenant);
    }

    /** Oublie les fenêtres déjà closes : un compteur partagé ne grossit pas sans fin. */
    public int oublierLesFenetresCloses() {
        return compteur.oublierLesFenetresCloses(horloge.instant());
    }
}
