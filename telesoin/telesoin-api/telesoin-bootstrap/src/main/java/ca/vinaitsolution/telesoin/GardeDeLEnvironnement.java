package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.VerifierLEnvironnementDeLaBase;
import ca.vinaitsolution.telesoin.application.plateforme.VerifierLEnvironnementDeLaBase.Verification;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

/**
 * Devis 16.12 (ADR-0086) — au démarrage, l'instance confronte la nature qu'elle déclare ({@code TELESOIN_ENVIRONNEMENT})
 * à l'empreinte de sa base, et refuse de démarrer si l'une est de production et l'autre non.
 *
 * <p>La vérification a lieu une fois tous les composants créés — donc après les migrations, dont dépend tout accès
 * à la base — et avant que le serveur n'ouvre son port ou que les tâches planifiées ne partent : une instance
 * refusée n'a rien servi, rien écrit hors de l'estampillage, et son journal dit pourquoi et quoi faire.
 */
public class GardeDeLEnvironnement implements SmartInitializingSingleton {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDeLEnvironnement.class);

    private final VerifierLEnvironnementDeLaBase verifier;
    private final String natureDeclaree;

    public GardeDeLEnvironnement(VerifierLEnvironnementDeLaBase verifier, String natureDeclaree) {
        this.verifier = verifier;
        this.natureDeclaree = natureDeclaree;
    }

    @Override
    public void afterSingletonsInstantiated() {
        Verification verification = verifier.executer(NatureDEnvironnement.declaree(natureDeclaree));
        EmpreinteDEnvironnement empreinte = verification.empreinte();
        if (verification.estampillee()) {
            JOURNAL.warn("Base estampillée « {} » ({}) à ce premier démarrage : ses sauvegardes en garderont la marque "
                    + "(Devis 16.12, ADR-0086).", empreinte.nature().libelle(), empreinte.identifiant());
            return;
        }
        JOURNAL.info("Base « {} » ({}, estampillée le {} : {}) admise pour cette instance.",
                empreinte.nature().libelle(), empreinte.identifiant(), empreinte.estampilleeLe(), empreinte.origine());
    }
}
