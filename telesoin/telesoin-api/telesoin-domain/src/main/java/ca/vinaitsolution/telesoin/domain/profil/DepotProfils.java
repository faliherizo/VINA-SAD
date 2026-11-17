package ca.vinaitsolution.telesoin.domain.profil;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Port des profils d'utilisateur. */
public interface DepotProfils {

    void enregistrer(ProfilUtilisateur profil);

    Optional<ProfilUtilisateur> parIdentifiant(String identifiantUtilisateur,
                                               IdentifiantEtablissement etablissement);

    /**
     * Profils d'un ensemble de personnes, en une seule interrogation.
     *
     * <p>Une liste de correspondants en demanderait sinon un par ligne : sur un dossier suivi par
     * une équipe de dix personnes, l'écran ferait onze allers-retours pour afficher dix noms.
     */
    List<ProfilUtilisateur> parIdentifiants(Collection<String> identifiants,
                                            IdentifiantEtablissement etablissement);
}
