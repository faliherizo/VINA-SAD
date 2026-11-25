package ca.vinaitsolution.telesoin.domain.analytique;

/** Port de l'aléa des mots de passe de lecture : injecté, pour que les essais restent déterministes (ADR-0098). */
public interface GenerateurDeMotsDePasse {

    MotDePasseDeLecture generer();
}
