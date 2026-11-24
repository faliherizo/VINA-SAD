package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Devis 16.12 (ADR-0086) — au démarrage, confronter la nature que l'instance déclare à l'empreinte de sa base.
 *
 * <p>Une base qui attend son empreinte — neuve, ou déployée avant la migration 126 — la reçoit ici, à la nature
 * déclarée : cela n'interdit rien. Une base déjà estampillée admet l'instance ou la refuse
 * ({@link EmpreinteDEnvironnement#admettre}); le refus est une exception typée qui fait échouer le démarrage.
 */
public class VerifierLEnvironnementDeLaBase {

    private final DepotEmpreinteDEnvironnement depot;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public VerifierLEnvironnementDeLaBase(DepotEmpreinteDEnvironnement depot, Clock horloge,
                                          Supplier<UUID> identifiants) {
        this.depot = depot;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * L'empreinte en vigueur, et si ce démarrage l'a inscrite.
     *
     * @param empreinte    l'empreinte de la base, qui admet l'instance
     * @param estampillee  vrai si la base attendait son empreinte et l'a reçue à ce démarrage
     */
    public record Verification(EmpreinteDEnvironnement empreinte, boolean estampillee) {
    }

    /**
     * @throws ca.vinaitsolution.telesoin.domain.plateforme.EnvironnementIncompatible si l'instance ne peut pas
     *         travailler sur cette base
     */
    public Verification executer(NatureDEnvironnement declaree) {
        Optional<EmpreinteDEnvironnement> lue = depot.lire();
        EmpreinteDEnvironnement empreinte = lue.orElseGet(() -> depot.estampiller(
                EmpreinteDEnvironnement.auPremierDemarrage(declaree, identifiants.get(), horloge.instant())));
        empreinte.admettre(declaree);
        return new Verification(empreinte, lue.isEmpty());
    }
}
