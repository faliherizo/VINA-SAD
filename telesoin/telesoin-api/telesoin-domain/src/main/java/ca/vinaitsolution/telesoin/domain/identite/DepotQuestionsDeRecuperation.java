package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Optional;

/** Questions de récupération, rattachées aux comptes de connexion. */
public interface DepotQuestionsDeRecuperation {

    Optional<QuestionsDeRecuperation> parCompte(String identifiantCompte);

    void enregistrer(QuestionsDeRecuperation questions);

    void retirer(String identifiantCompte);
}
