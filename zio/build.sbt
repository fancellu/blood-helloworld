val zioVersion = "2.1.28"

lazy val root = (project in file("."))
  .settings(
    name         := "zio-helloworld",
    version      := "0.1.0",
    scalaVersion := "3.10.1",
    run / fork   := true,
    libraryDependencies ++= Seq(
      "dev.zio" %% "zio"          % zioVersion,
      "dev.zio" %% "zio-test"     % zioVersion % Test,
      "dev.zio" %% "zio-test-sbt" % zioVersion % Test
    )
  )
