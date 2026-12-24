package com.yinclient.module.impl.visual.cosmetics;

/** Para onde vai o desenho: o OpenGL direto no 1.8.9, ou o {@code Recorder} das versões novas. */
public interface Pen {
    /** Quanto a cabeça desce ao agachar, em blocos: 1 pixel no modelo da 1.8.9. */
    default float sneakHead() {
        return 0.0625F;
    }


    void push();

    void pop();

    void translate(double x, double y, double z);

    /** Gira em graus em torno do eixo, como o OpenGL antigo. */
    void rotate(double degrees, double x, double y, double z);

    void scale(double x, double y, double z);

    /** Quatro vértices {x, y, z} em blocos, de uma cor só. */
    void quad(int argb, double... p);

    /** Capa com a imagem do usuário; falso onde não há esse recurso, e sai o desenho comum. */
    default boolean picture(int texture, float swing, float age, int flow) {
        return false;
    }
}
