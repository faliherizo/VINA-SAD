package ca.vinaitsolution.telesoin.infrastructure.web.externe;

/**
 * Les expressions d'autorisation des adresses de l'API d'échange externe, une par scope (ADR-0096).
 *
 * <p>Des constantes, parce qu'une annotation n'accepte qu'une constante (une interface : rien à instancier); leur concordance avec
 * {@link ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange} est vérifiée par essai, et un test
 * d'architecture exige l'une d'elles sur chaque point d'entrée externe.
 */
public interface ScopesExiges {

    String DEMANDES_LIRE = "hasAuthority('SCOPE_telesoin.demandes.lire')";
    String DEMANDES_REPONDRE = "hasAuthority('SCOPE_telesoin.demandes.repondre')";
    String MANDATS_ECHANGER = "hasAuthority('SCOPE_telesoin.mandats.echanger')";
    String SERVICES_DECLARER = "hasAuthority('SCOPE_telesoin.services.declarer')";
    String PIECES_DEPOSER = "hasAuthority('SCOPE_telesoin.pieces.deposer')";
    String HORAIRES_RELEVER = "hasAuthority('SCOPE_telesoin.horaires.relever')";
}
