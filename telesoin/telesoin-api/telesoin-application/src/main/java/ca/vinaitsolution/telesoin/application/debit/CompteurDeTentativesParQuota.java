package ca.vinaitsolution.telesoin.application.debit;

import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import ca.vinaitsolution.telesoin.domain.debit.Consommation;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import java.time.Duration;
import java.util.Optional;

/**
 * Le frein des tentatives d'authentification (Devis 18.14) compté par le compteur de quotas.
 *
 * <p>Avec le compteur partagé, la limite de tentatives vaut pour l'ensemble des instances de l'API,
 * et non plus pour chacune : derrière un répartiteur à N instances, la pulvérisation ne gagne plus un
 * facteur N (ADR-0049, reste du lot 2 de l'ADR-0025).
 */
public class CompteurDeTentativesParQuota implements CompteurDeTentatives {

    private final ConsommerUnQuota quotas;

    public CompteurDeTentativesParQuota(ConsommerUnQuota quotas) {
        this.quotas = quotas;
    }

    @Override
    public Optional<Duration> consommer(String cle, int maximum, Duration fenetre) {
        Consommation consommation = quotas.consommer("tentatives:" + cle, new Quota(maximum, fenetre));
        return consommation.acceptee() ? Optional.empty() : Optional.of(consommation.reinitialisation());
    }
}
