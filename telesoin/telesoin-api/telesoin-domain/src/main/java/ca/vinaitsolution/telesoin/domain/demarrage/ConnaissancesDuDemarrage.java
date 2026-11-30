package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Optional;

/**
 * Ce que le contrôle d'un fichier de démarrage doit savoir de l'établissement (critère 19.13, ADR-0128) : son registre,
 * ses suivis ouverts, ses protocoles publiés et ses équipes. Lu sous l'établissement de la personne qui importe — la
 * sécurité au niveau des lignes de la base le garantit en plus du filtre.
 */
public interface ConnaissancesDuDemarrage {

    /** La fiche du registre portant ce numéro, s'il y en a une : c'est le rapprochement. */
    Optional<Usager> usager(NumeroAssuranceMaladie nam);

    /** Le suivi actif ou suspendu de l'usager, s'il en a un. */
    Optional<EpisodeSuivi> suiviOuvert(IdentifiantUsager usager);

    /** Le dossier est archivé (ADR-0092) : il est en lecture seule, aucun suivi ne s'y ouvre. */
    boolean estArchive(IdentifiantUsager usager);

    /** La télésurveillance est offerte à l'établissement : une ligne peut demander un protocole (ADR-0166). */
    boolean telesuiviOffert();

    /** Cette version du protocole est publiée pour l'établissement. */
    boolean protocolePublie(String code, int version);

    /** Cette équipe existe dans l'établissement et est active. */
    boolean equipeActive(IdentifiantEquipe equipe);
}
