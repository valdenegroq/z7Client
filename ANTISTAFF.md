# AntiStaff V2
Correcciones: eliminado WATCHING_YOU y los porcentajes; la confianza es el numero de fuentes independientes (TAB, entidad, chat);
los mensajes de salida se validan con una regex completa; espera de 5 s al entrar; perfiles JSON por servidor con recuperacion.
Probado: logica y archivos (tests/AntiStaffTest.java), con datos simulados.
NO probado: integracion con Minecraft (manager, eventos, pantalla) ni compilacion del mod.
Limites: un vanish que elimine TAB y entidad y falsee la salida no se detecta. Nada indica que alguien te este mirando.
