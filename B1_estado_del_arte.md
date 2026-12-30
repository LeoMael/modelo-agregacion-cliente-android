# Estado del arte

La integración de servicios universitarios se resuelve sobre todo en el servidor: la aplicación móvil consume una capa común de servicios (Yilmazel & Ekin, 2015) o depende de un bus central (Kiy et al., 2015). Las *super apps* trasladan la agregación al cliente, pero ejecutan las mini-apps dentro de la aplicación anfitriona (Y. Zhang et al., 2021), con fallas documentadas de control de acceso y aislamiento (C. Wang et al., 2023; M. Zhang et al., 2025). Los microfrontends permiten desplegar módulos por separado en la web (Nikulina & Khatsko, 2023); en el móvil nativo, Capdepon et al. (2024) concluyen que la composición solo es viable antes de compilar. Android aísla las aplicaciones entre sí (Mayrhofer et al., 2021), y LTI ofrece un contrato abierto para integrar herramientas educativas, aunque en la web y el servidor (IMS Global Learning Consortium, 2019). Estos mecanismos existen por separado. En la literatura revisada no se encontró un modelo abierto que los articule para agregar, en el cliente móvil educativo, servicios independientes de distintos publicadores, incorporados en tiempo de ejecución, aislados por proceso y con acceso a los datos sujeto al consentimiento del usuario. Ese es el vacío que aborda esta tesis.

## Referencias

Capdepon, Q., Hlad, N., Verhaeghe, B., & Seriai, A.-D. (2024). Assessing the feasibility of micro frontend architecture in native mobile app development. En Proceedings of the 39th IEEE/ACM International Conference on Automated Software Engineering (ASE '24) (pp. 2309–2313). ACM. https://doi.org/10.1145/3691620.3695313

IMS Global Learning Consortium. (2019). Learning Tools Interoperability core specification (Versión 1.3) [IMS Final Release]. https://www.imsglobal.org/spec/lti/v1p3

Kiy, A., Geßner, H., Grünewald, F., & Lucke, U. (2015). A hybrid and modular framework for mobile campus applications. i-com, 14(1), 63–73. https://doi.org/10.1515/icom-2015-0016

Mayrhofer, R., Vander Stoep, J., Brubaker, C., & Kralevich, N. (2021). The Android platform security model. ACM Transactions on Privacy and Security, 24(3), 1–35. https://doi.org/10.1145/3448609

Nikulina, O. M., & Khatsko, K. O. (2023). Method of converting the monolithic architecture of a front-end application to microfrontends. Bulletin of the National Technical University "KhPI". Series: System Analysis, Control and Information Technologies, 2(10), 79–84. https://doi.org/10.20998/2079-0023.2023.02.12

Wang, C., Zhang, Y., & Lin, Z. (2023). Uncovering and exploiting hidden APIs in mobile super apps (arXiv:2306.08134). arXiv. https://doi.org/10.48550/arXiv.2306.08134

Yilmazel, O., & Ekin, E. (2015). Mobile applications at a mega university: Anadolu University campus app. Asian Association of Open Universities Journal, 10(1), 13–21. https://doi.org/10.1108/AAOUJ-10-01-2015-B003

Zhang, M., Wang, S., Zheng, G., Zhao, Y., & Wang, H. (2025). Demystifying cookie sharing risks in WebView-based mobile app-in-app ecosystems (arXiv:2510.24141). arXiv. https://doi.org/10.48550/arXiv.2510.24141

Zhang, Y., Turkistani, B., Yang, A. Y., Zuo, C., & Lin, Z. (2021). A measurement study of WeChat mini-apps. Proceedings of the ACM on Measurement and Analysis of Computing Systems, 5(2), Artículo 14. https://doi.org/10.1145/3460081
