# Mudanças reais isoladas (073_jooq_org.jooq.impl.DSL_coalesce(Field))

Membros com mudança real: 1 | mudanças só de comentário/formatação ignoradas: 0
- imports merge: +0 -3 (ignorados)

---
## Mudança real 1: `DSL#coalesce(Field,T)`

| versão | estado | linhas |
|---|---|---|
| base | ausente | - |
| left | ADICIONADO | 7424-7427 |
| right | ADICIONADO | 7426-7429 |
| merge | ADICIONADO | 7421-7424 |

Igualdades: L==R não | M==L sim | M==R não

### Diff real (AST normalizado, sem comentários/formatação)

**base → left**
```diff
+ @Support
+ public static <T>Field<T> coalesce(Field<T> field, T value) {
+     return coalesce(field, Utils.field(value, field));
+ }
```

**base → right**
```diff
+ @Support
+ public static <T>Field<T> coalesce(Field<T> field, T value) {
+     return coalesce(field, Utils.field(value));
+ }
```

**base → merge** — idêntico ao diff base → left

### 1. Variáveis usadas no corpo
- tipo/estático referenciado `Utils` [L, M, R]

### 2. Métodos invocados no corpo
- externo `Utils.field/1` [R]
- externo `Utils.field/2` [L, M]
- candidato no arquivo `DSL#coalesce(Field,Field[])` [L, M, R]
  ```java
      @Support
      public static <T> Field<T> coalesce(Field<T> field, Field<?>... fields) {
          return new Coalesce<T>(nullSafeDataType(field), nullSafe(combine(field, fields)));
      }
  ```
- candidato no arquivo `DSL#coalesce(Field,T)` [L, M, R]
- candidato no arquivo `DSL#coalesce(T,T[])` [L, M, R]
  ```java
      @Support
      public static <T> Field<T> coalesce(T value, T... values) {
          return coalesce(Utils.field(value), Utils.fields(values).toArray(new Field[0]));
      }
  ```

### 3. Métodos que usam variáveis modificadas aqui
(nenhuma variável de classe/objeto é modificada nesta mudança)
