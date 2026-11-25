package ca.vinaitsolution.telesoin.domain.antivirus;

/**
 * Port de l'analyse antivirus des fichiers reçus (critères 3.7 et 8.4, ADR-0089, ADR-0094). Le choix de l'analyseur
 * est une décision de l'organisme et une donnée de configuration : l'implémentation livrée par défaut répond « non
 * analysé » et n'invente aucun verdict; l'adaptateur ClamAV interroge un service {@code clamd}.
 *
 * <p>Contrat commun à toutes les implémentations (tests de contrat) : l'analyse <strong>ne lève jamais</strong>
 * d'exception pour un service indisponible, un délai dépassé ou un fichier trop gros pour l'analyseur — elle répond
 * alors {@link EtatDAnalyse#NON_ANALYSE} et dit pourquoi; elle ne répond jamais {@link EtatDAnalyse#SAIN} pour un
 * fichier qu'elle n'a pas lu en entier. Ce qu'on fait d'un fichier non analysé relève de
 * {@link RegleDesFichiersNonAnalyses}, non de l'analyseur.
 */
public interface AnalyseurDeFichiers {

    Analyse analyser(String nomDuFichier, byte[] contenu);
}
