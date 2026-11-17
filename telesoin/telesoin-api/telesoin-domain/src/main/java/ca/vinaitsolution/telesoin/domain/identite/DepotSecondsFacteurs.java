package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Optional;

/** Seconds facteurs, rattachés aux comptes de connexion. */
public interface DepotSecondsFacteurs {

    Optional<SecondFacteur> parCompte(String identifiantCompte);

    void enregistrer(SecondFacteur facteur);

    void retirer(String identifiantCompte);
}
