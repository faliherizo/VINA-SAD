package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Réserve les numéros de référence des demandes de soutien (ADR-0105), en JPQL portable (US-609-h13, ADR-0267; elle
 * remplace l'upsert par SGBD de l'ADR-0258) : un rang par année, commun à la plateforme.
 *
 * <p>L'incrément atomique est le contrat : deux ouvertures simultanées n'obtiennent jamais le même rang, et les rangs
 * d'une année se suivent sans trou. {@link IncrementSousConcurrence}, dans la transaction de la billetterie :
 * {@code update … set dernier = dernier + 1} pose le verrou de la ligne de l'année, et la lecture qui suit rend le rang
 * que cet incrément a écrit; les réservations concurrentes s'attendent sur ce verrou. La première réservation d'une
 * année ouvre la ligne au rang 1 ({@code on conflict do nothing}); si une autre l'ouvre au même instant, la seconde se
 * rejoue sur la ligne gagnante et prend le rang 2.
 */
@Component
public class ReservationDesNumerosDeBillets {

    private final CompteurDeBilletsRepository compteurs;
    private final IncrementSousConcurrence increment;

    public ReservationDesNumerosDeBillets(CompteurDeBilletsRepository compteurs,
                                          PlatformTransactionManager transactions) {
        this.compteurs = compteurs;
        this.increment = new IncrementSousConcurrence(transactions);
    }

    /** Le prochain numéro de l'année, réservé : il ne sera rendu à personne d'autre. */
    public NumeroDeReference reserver(int annee) {
        return NumeroDeReference.de(annee, increment.executer(() -> compteurs.avancer(annee),
                () -> compteurs.dernier(annee), () -> compteurs.ouvrir(annee)));
    }
}
