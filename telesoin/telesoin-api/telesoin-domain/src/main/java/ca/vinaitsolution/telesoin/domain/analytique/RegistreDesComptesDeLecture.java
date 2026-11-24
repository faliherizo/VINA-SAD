package ca.vinaitsolution.telesoin.domain.analytique;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Port du registre des comptes PostgreSQL de lecture analytique (critère 11.3, ADR-0098).
 *
 * <p>L'adaptateur crée et révoque de vrais rôles de la base; il n'en transmet jamais le mot de passe en clair, seulement
 * son vérificateur.
 */
public interface RegistreDesComptesDeLecture {

    /** Tous les comptes, actifs et révoqués, de tous les établissements : la vue de l'exploitation. */
    List<CompteDeLecture> comptes();

    Optional<CompteDeLecture> compte(NomDeCompteDeLecture nom);

    /** Vrai si un rôle de ce nom existe déjà dans la base, compte de lecture ou non. */
    boolean nomPris(NomDeCompteDeLecture nom);

    /** Crée le rôle de connexion, membre du groupe de lecture, et l'accès à son établissement. */
    void ouvrir(CompteDeLecture compte, MotDePasseDeLecture motDePasse);

    /** Retire la connexion et l'appartenance au groupe; date la révocation. Faux si le compte n'était pas actif. */
    boolean revoquer(NomDeCompteDeLecture nom, String par, Instant le);
}
