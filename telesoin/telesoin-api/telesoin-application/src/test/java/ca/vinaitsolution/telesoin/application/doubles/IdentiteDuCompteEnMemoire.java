package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Le second facteur et les questions de récupération des comptes (US-645), en mémoire, par identifiant de compte —
 * comme les adaptateurs réels, qui ne les cloisonnent pas eux-mêmes.
 */
public final class IdentiteDuCompteEnMemoire {

    private IdentiteDuCompteEnMemoire() {
    }

    /** Les seconds facteurs, remplacés à l'écriture. */
    public static final class Facteurs implements DepotSecondsFacteurs {

        public final Map<String, SecondFacteur> contenu = new HashMap<>();

        /** Un second facteur confirmé, actif, sur ce compte. */
        public void actif(String compte) {
            enregistrer(SecondFacteur.reconstituer(compte, "JBSWY3DPEHPK3PXP", new SecondFacteur.EtatPersiste(
                    SecondFacteur.Etat.ACTIF, Set.of(), null, 0, null)));
        }

        @Override
        public Optional<SecondFacteur> parCompte(String identifiantCompte) {
            return Optional.ofNullable(contenu.get(identifiantCompte));
        }

        @Override
        public void enregistrer(SecondFacteur facteur) {
            contenu.put(facteur.identifiantCompte(), facteur);
        }

        @Override
        public void retirer(String identifiantCompte) {
            contenu.remove(identifiantCompte);
        }
    }

    /** Les questions de récupération, remplacées à l'écriture; chaque enregistrement est compté. */
    public static final class Questions implements DepotQuestionsDeRecuperation {

        public final Map<String, QuestionsDeRecuperation> contenu = new HashMap<>();
        public int enregistrements;

        @Override
        public Optional<QuestionsDeRecuperation> parCompte(String identifiantCompte) {
            return Optional.ofNullable(contenu.get(identifiantCompte));
        }

        @Override
        public void enregistrer(QuestionsDeRecuperation questions) {
            enregistrements++;
            contenu.put(questions.identifiantCompte(), questions);
        }

        @Override
        public void retirer(String identifiantCompte) {
            contenu.remove(identifiantCompte);
        }
    }
}
